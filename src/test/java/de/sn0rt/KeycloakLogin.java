package de.sn0rt;

import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;

/**
 * A minimal browser that logs in on Keycloak's real pages.
 */
class KeycloakLogin
{
	private static final Pattern FORM_ACTION = Pattern.compile("action=\"([^\"]+)\"");
	private static final Pattern HIDDEN_FIELD = Pattern.compile("<input type=\"hidden\" name=\"([^\"]+)\" value=\"([^\"]*)\"");
	private static final Map<String, Map<String, String>> SESSIONS = new ConcurrentHashMap<>();

	private final Map<String, Map<String, String>> cookies = new HashMap<>();
	private URI location;
	private Response page;

	/** Session cookies of a user from keycloak/dev-users.json. */
	static Map<String, String> session(String username)
	{
		return SESSIONS.computeIfAbsent(username, name -> new KeycloakLogin().open("/login").submit("username", name, "password", name + "-oink-oink").appCookies());
	}

	KeycloakLogin open(String url)
	{
		location = URI.create("http://localhost:8081").resolve(url);
		return follow(request().get(location));
	}

	KeycloakLogin submit(String... fields)
	{
		Matcher action = FORM_ACTION.matcher(page.asString());
		if (!action.find())
		{
			throw new AssertionError("No form on " + location + ": " + page.asString());
		}
		location = location.resolve(action.group(1).replace("&amp;", "&"));
		RequestSpecification request = request();
		HIDDEN_FIELD.matcher(page.asString()).results().forEach(field -> request.formParam(field.group(1), field.group(2)));
		for (int i = 0; i < fields.length; i += 2)
		{
			request.formParam(fields[i], fields[i + 1]);
		}
		return follow(request.post(location));
	}

	String body()
	{
		return page.asString();
	}

	URI location()
	{
		return location;
	}

	Map<String, String> appCookies()
	{
		return cookies.get("localhost:8081");
	}

	private KeycloakLogin follow(Response response)
	{
		store(response);
		while (response.header("Location") != null)
		{
			location = location.resolve(response.header("Location"));
			response = request().get(location);
			store(response);
		}
		page = response;
		return this;
	}

	private RequestSpecification request()
	{
		return given().urlEncodingEnabled(false).noFilters().header("Accept", "text/html")
			.cookies(cookies.getOrDefault(location.getAuthority(), Map.of()))
			.redirects().follow(false);
	}

	private void store(Response response)
	{
		Map<String, String> jar = cookies.computeIfAbsent(location.getAuthority(), key -> new HashMap<>());
		response.cookies().forEach((name, value) -> {
			if (value.isEmpty())
			{
				jar.remove(name);
			}
			else
			{
				jar.put(name, value);
			}
		});
	}
}

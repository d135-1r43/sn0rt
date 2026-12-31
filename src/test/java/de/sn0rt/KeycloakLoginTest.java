package de.sn0rt;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Logs in through a real Keycloak started by Dev Services.
 */
@QuarkusTest
@TestProfile(KeycloakLoginTest.KeycloakEnabled.class)
class KeycloakLoginTest
{
	private static final Pattern FORM_ACTION = Pattern.compile("action=\"([^\"]+)\"");

	public static class KeycloakEnabled implements QuarkusTestProfile
	{
		@Override
		public Map<String, String> getConfigOverrides()
		{
			return Map.of("sn0rt.keycloak.enabled", "true");
		}
	}

	@Inject
	UserRepository userRepository;

	@AfterEach
	void cleanup()
	{
		QuarkusTransaction.requiringNew().run(() -> userRepository.delete("role", User.USER));
	}

	@Test
	void shouldKeepKeycloakUserWaitingUntilAccepted()
	{
		// given - alice is an admin in Keycloak, which must not matter here
		Map<String, String> session = logInWithKeycloak("alice");

		// when & then
		given().cookies(session).get("/admin").then().statusCode(403);
		given().cookies(session).get("/account").then().statusCode(200).body(containsString("Waiting for approval"));

		// when
		User alice = QuarkusTransaction.requiringNew().call(() -> userRepository.listPending().getFirst());
		given().auth().preemptive().basic("admin", "admin").redirects().follow(false).post("/admin/users/" + alice.id + "/accept").then().statusCode(303);

		// then
		assertEquals("alice", alice.displayName);
		assertTrue(alice.isKeycloak());
		given().cookies(session).get("/admin").then().statusCode(200).body(containsString("Your Short URLs (0)"));
		given().cookies(session).get("/admin/users").then().statusCode(403);
	}

	@Test
	void shouldLogOutOfKeycloak()
	{
		// given
		Map<String, String> session = logInWithKeycloak("bob");

		// when
		String logout = given().cookies(session).redirects().follow(false).post("/logout").then().statusCode(303).extract().header("Location");

		// then
		given().cookies(session).redirects().follow(false).get(logout)
			.then().statusCode(302).header("Location", containsString("/protocol/openid-connect/logout"));
	}

	private static Map<String, String> logInWithKeycloak(String username)
	{
		Map<String, String> appCookies = new HashMap<>();
		Map<String, String> keycloakCookies = new HashMap<>();
		Response toKeycloak = get("/login/keycloak", appCookies);
		Response loginForm = get(toKeycloak.header("Location"), keycloakCookies);
		Matcher action = FORM_ACTION.matcher(loginForm.asString());
		assertTrue(action.find(), () -> "Keycloak should show a login form, not: " + loginForm.statusLine() + loginForm.headers() + " after " + toKeycloak.header("Location"));

		Response toApp = given().urlEncodingEnabled(false).cookies(keycloakCookies).redirects().follow(false)
			.formParam("username", username).formParam("password", username)
			.post(URI.create(action.group(1).replace("&amp;", "&")));

		String next = toApp.header("Location");
		while (next != null && !next.endsWith("/admin"))
		{
			next = get(next, appCookies).header("Location");
		}
		assertNotNull(next, "Login should end on the dashboard");
		return appCookies;
	}

	private static Response get(String location, Map<String, String> cookies)
	{
		Response response = given().urlEncodingEnabled(false).cookies(cookies).redirects().follow(false).get(URI.create(location));
		cookies.putAll(response.cookies());
		return response;
	}
}

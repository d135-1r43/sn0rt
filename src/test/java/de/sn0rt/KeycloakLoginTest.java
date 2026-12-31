package de.sn0rt;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import jakarta.inject.Inject;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Uses the realm that is deployed, keycloak/realm-sn0rt.json.
 */
@QuarkusTest
class KeycloakLoginTest
{
	@Inject
	UserRepository userRepository;

	@Inject
	ShortUrlRepository shortUrlRepository;

	@ConfigProperty(name = "quarkus.oidc.auth-server-url")
	String realmUrl;

	@AfterEach
	void cleanup()
	{
		QuarkusTransaction.requiringNew().run(() -> {
			shortUrlRepository.deleteAll();
			userRepository.deleteAll();
		});
	}

	@Test
	void shouldMakeFirstAdminChooseNewPassword()
	{
		// given
		KeycloakLogin browser = new KeycloakLogin().open("/login");

		// when
		browser.submit("username", "admin", "password", "one-time-oink");

		// then
		assertTrue(browser.body().contains("Choose a password"));

		// when
		browser.submit("password-new", "truffle-truffle", "password-confirm", "truffle-truffle");

		// then
		assertEquals("/admin", browser.location().getPath());
		given().cookies(browser.appCookies()).get("/admin/users").then().statusCode(200);
	}

	@Test
	void shouldLetNewPersonRequestAccess()
	{
		// given
		KeycloakLogin browser = new KeycloakLogin().open("/login");
		String register = browser.body().replaceAll("(?s).*href=\"([^\"]*/registration[^\"]*)\".*", "$1").replace("&amp;", "&");

		// when
		browser.open(browser.location().resolve(register).toString())
			.submit("username", "piggy", "email", "piggy@example.test", "reason", "Club newsletter", "password", "oink-oink-oink", "password-confirm", "oink-oink-oink");

		// then
		assertEquals("/account", browser.location().getPath());
		assertTrue(browser.body().contains("Waiting for approval"));
		User piggy = QuarkusTransaction.requiringNew().call(() -> userRepository.listPending().getFirst());
		assertEquals("piggy", piggy.displayName);
		assertEquals("Club newsletter", piggy.reason);
	}

	@Test
	void shouldLogOutOfKeycloak()
	{
		// given
		KeycloakLogin browser = new KeycloakLogin().open("/login").submit("username", "carol", "password", "carol-oink-oink");

		// when
		String logout = given().cookies(browser.appCookies()).redirects().follow(false).post("/logout").then().statusCode(303).extract().header("Location");
		browser.open(logout);

		// then
		assertEquals("/", browser.location().getPath());
		assertTrue(browser.open("/login").body().contains("Log in"));
	}

	@Test
	void shouldAcceptTokenFromDeviceLoginInApi()
	{
		// given
		JsonPath device = given().formParam("client_id", "sn0rt-cli").post(realmUrl + "/protocol/openid-connect/auth/device")
			.then().statusCode(200).extract().jsonPath();
		new KeycloakLogin().open(device.getString("verification_uri_complete"))
			.submit("username", "alice", "password", "alice-oink-oink")
			.submit("accept", "Yes");

		// when
		String token = given().formParam("client_id", "sn0rt-cli")
			.formParam("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
			.formParam("device_code", device.getString("device_code"))
			.post(realmUrl + "/protocol/openid-connect/token")
			.then().statusCode(200).extract().path("access_token");

		// then
		given().auth().oauth2(token).contentType("application/json").body("{\"url\":\"https://example.com\"}").post("/shorten")
			.then().statusCode(200).body("originalUrl", containsString("example.com"));
		given().auth().oauth2(token).accept("application/json").get(realmUrl + "/account/").then().statusCode(200);
		given().auth().oauth2("not-a-token").get("/stats/any").then().statusCode(401);
	}
}

package de.sn0rt;

import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class MultiUserTest
{
	@Inject
	UserRepository userRepository;

	@Inject
	ShortUrlRepository shortUrlRepository;

	@AfterEach
	@Transactional
	void cleanup()
	{
		shortUrlRepository.deleteAll();
		userRepository.delete("role", User.USER);
	}

	@ParameterizedTest
	@CsvSource({ "POST,/shorten", "GET,/stats/code", "PUT,/code", "DELETE,/code" })
	void shouldRequireLoginForApi(String method, String path)
	{
		// given
		String body = "{\"url\":\"https://example.com\"}";

		// when & then
		given().contentType(ContentType.JSON).body(body)
			.when().request(method, path)
			.then().statusCode(401).header("WWW-Authenticate", containsString("Bearer"));
	}

	@Test
	void shouldSendBrowsersToLoginPage()
	{
		// given
		String accept = "text/html,application/xhtml+xml";

		// when & then
		given().redirects().follow(false).header("Accept", accept)
			.when().get("/admin")
			.then().statusCode(303).header("Location", endsWith("/login"));
	}

	@Test
	void shouldNotLetNewUserCreateLinksUntilAccepted()
	{
		// given
		shorten("bob", "early").then().statusCode(403);
		Long id = findUser("bob").id;

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + id + "/accept").then().statusCode(303);

		// then
		shorten("bob", "accepted").then().statusCode(200);
	}

	@Test
	void shouldShowWaitingUserToAdmin()
	{
		// given
		createUser("bob", UserStatus.PENDING);

		// when & then
		asAdmin().get("/admin/users")
			.then().statusCode(200)
			.body(containsString("Waiting for approval (1)"))
			.body(containsString("bob@example.test"))
			.body(containsString("Links for bob"));
	}

	@Test
	void shouldKeepRejectedUserOutOfTheQueue()
	{
		// given
		User spammer = createUser("bob", UserStatus.PENDING);

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + spammer.id + "/reject").then().statusCode(303);

		// then
		as("bob").get("/account").then().statusCode(200).body(containsString("Account blocked"));
		assertEquals(UserStatus.BLOCKED, findUser("bob").status);
	}

	@Test
	void shouldStopRedirectsOfBlockedUser()
	{
		// given
		User spammer = createUser("bob", UserStatus.ACTIVE);
		shorten("bob", "spam").then().statusCode(200);
		given().redirects().follow(false).get("/spam").then().statusCode(303);

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + spammer.id + "/block").then().statusCode(303);

		// then
		given().redirects().follow(false).get("/spam").then().statusCode(404);
		shorten("bob", "more").then().statusCode(403);
	}

	@Test
	void shouldHideLinksFromOtherUsers()
	{
		// given
		createUser("bob", UserStatus.ACTIVE);
		createUser("carol", UserStatus.ACTIVE);
		shorten("bob", "bobs").then().statusCode(200);

		// when & then
		as("carol").get("/admin").then().statusCode(200).body(containsString("Your Short URLs (0)")).body(not(containsString("bobs")));
		as("carol").get("/stats/bobs").then().statusCode(404);
		as("carol").contentType(ContentType.JSON).body("{\"url\":\"https://evil.example\"}").put("/bobs").then().statusCode(404);
		as("carol").delete("/bobs").then().statusCode(404);
		as("carol").get("/admin/qr/bobs/pdf").then().statusCode(404);
		as("carol").redirects().follow(false).post("/admin/delete/bobs").then().header("Location", containsString("error="));
		as("bob").get("/stats/bobs").then().statusCode(200).body("originalUrl", equalTo("https://example.com"));
		asAdmin().get("/admin").then().body(containsString("bobs")).body(containsString("Owner: bob"));
	}

	@Test
	void shouldKeepUserManagementForAdmins()
	{
		// given
		User bob = createUser("bob", UserStatus.ACTIVE);
		User waiting = createUser("carol", UserStatus.PENDING);

		// when & then
		as("bob").get("/admin/users").then().statusCode(403);
		as("bob").post("/admin/users/" + waiting.id + "/accept").then().statusCode(403);
		as("bob").post("/admin/users/" + bob.id + "/block").then().statusCode(403);
		assertEquals(UserStatus.PENDING, findUser("carol").status);
	}

	@Test
	void shouldNotBlockAdmin()
	{
		// given
		asAdmin().get("/account").then().statusCode(200);
		Long adminId = findUser("alice").id;

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + adminId + "/block").then().header("Location", containsString("error="));

		// then
		assertTrue(findUser("alice").isActive());
	}

	@Test
	void shouldHandOldAdminsLinksToFirstKeycloakAdmin()
	{
		// given - an admin from before Keycloak was the only login
		Long oldAdminId = QuarkusTransaction.requiringNew().call(() -> {
			userRepository.delete("role", User.ADMIN);
			User oldAdmin = new User();
			oldAdmin.displayName = "admin";
			oldAdmin.role = User.ADMIN;
			oldAdmin.status = UserStatus.ACTIVE;
			userRepository.persist(oldAdmin);
			return oldAdmin.id;
		});

		// when
		asAdmin().get("/account").then().statusCode(200);

		// then
		assertEquals(oldAdminId, findUser("alice").id);
	}

	@Test
	void shouldShowWaitingPageToPendingUser()
	{
		// given
		createUser("carol", UserStatus.PENDING);

		// when & then
		as("carol").header("Accept", "text/html").redirects().follow(false).get("/admin")
			.then().statusCode(303).header("Location", endsWith("/account"));
		as("carol").get("/account").then().statusCode(200).body(containsString("Waiting for approval"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "javascript:alert(1)", "data:text/html,oink", "ftp://example.com", "https://exa mple.com", "example.com" })
	void shouldOnlyAcceptWebUrls(String url)
	{
		// given
		String body = "{\"url\":\"" + url + "\"}";

		// when & then
		asAdmin().contentType(ContentType.JSON).body(body).post("/shorten")
			.then().statusCode(400).body("error", containsString("http"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "login", "admin", "auth" })
	void shouldNotAllowReservedCodes(String code)
	{
		// given
		String user = "bob";
		createUser(user, UserStatus.ACTIVE);

		// when & then
		shorten(user, code).then().statusCode(409);
	}

	// Helper methods

	private static RequestSpecification as(String username)
	{
		return given().cookies(KeycloakLogin.session(username));
	}

	private static RequestSpecification asAdmin()
	{
		return as("alice");
	}

	private static Response shorten(String username, String code)
	{
		return as(username).contentType(ContentType.JSON)
			.body("{\"url\":\"https://example.com\",\"customCode\":\"" + code + "\"}")
			.post("/shorten");
	}

	private User createUser(String username, UserStatus status)
	{
		as(username).get("/account").then().statusCode(200);
		return QuarkusTransaction.requiringNew().call(() -> {
			User user = userRepository.find("displayName", username).firstResult();
			user.status = status;
			return user;
		});
	}

	private User findUser(String username)
	{
		return QuarkusTransaction.requiringNew().call(() -> userRepository.find("displayName", username).firstResult());
	}
}

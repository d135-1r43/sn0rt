package de.sn0rt;

import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.http.Cookies;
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
	private static final String PASSWORD = "oink-oink-oink";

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
			.then().statusCode(401).header("WWW-Authenticate", containsString("Basic"));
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
		register("piggy").then().statusCode(200).body(containsString("Request sent"));
		Long id = findUser("piggy").id;
		shorten("piggy", "early").then().statusCode(403);

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + id + "/accept").then().statusCode(303);

		// then
		shorten("piggy", "accepted").then().statusCode(200);
	}

	@Test
	void shouldShowWaitingUserToAdmin()
	{
		// given
		register("piggy").then().statusCode(200);

		// when & then
		asAdmin().get("/admin/users")
			.then().statusCode(200)
			.body(containsString("Waiting for approval (1)"))
			.body(containsString("piggy"))
			.body(containsString("Club newsletter"));
	}

	@Test
	void shouldDeleteRejectedLocalUser()
	{
		// given
		register("spammer").then().statusCode(200);

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + findUser("spammer").id + "/reject").then().statusCode(303);

		// then
		assertEquals(0, countUsers("spammer"));
	}

	@Test
	void shouldStopRedirectsOfBlockedUser()
	{
		// given
		User spammer = createUser("spammer", UserStatus.ACTIVE);
		shorten("spammer", "spam").then().statusCode(200);
		given().redirects().follow(false).get("/spam").then().statusCode(303);

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + spammer.id + "/block").then().statusCode(303);

		// then
		given().redirects().follow(false).get("/spam").then().statusCode(404);
		shorten("spammer", "more").then().statusCode(403);
	}

	@Test
	void shouldHideLinksFromOtherUsers()
	{
		// given
		createUser("alice", UserStatus.ACTIVE);
		createUser("bob", UserStatus.ACTIVE);
		shorten("alice", "alices").then().statusCode(200);

		// when & then
		as("bob").get("/admin").then().statusCode(200).body(containsString("Your Short URLs (0)")).body(not(containsString("alices")));
		as("bob").get("/stats/alices").then().statusCode(404);
		as("bob").contentType(ContentType.JSON).body("{\"url\":\"https://evil.example\"}").put("/alices").then().statusCode(404);
		as("bob").delete("/alices").then().statusCode(404);
		as("bob").get("/admin/qr/alices/pdf").then().statusCode(404);
		as("bob").redirects().follow(false).post("/admin/delete/alices").then().header("Location", containsString("error="));
		as("alice").get("/stats/alices").then().statusCode(200).body("originalUrl", equalTo("https://example.com"));
		asAdmin().get("/admin").then().body(containsString("alices")).body(containsString("Owner: alice"));
	}

	@Test
	void shouldKeepUserManagementForAdmins()
	{
		// given
		User alice = createUser("alice", UserStatus.ACTIVE);
		User waiting = createUser("waiting", UserStatus.PENDING);

		// when & then
		as("alice").get("/admin/users").then().statusCode(403);
		as("alice").post("/admin/users/" + waiting.id + "/accept").then().statusCode(403);
		as("alice").post("/admin/users/" + alice.id + "/block").then().statusCode(403);
		assertEquals(UserStatus.PENDING, findUser("waiting").status);
	}

	@Test
	void shouldNotBlockAdmin()
	{
		// given
		Long adminId = findUser("admin").id;

		// when
		asAdmin().redirects().follow(false).post("/admin/users/" + adminId + "/block").then().header("Location", containsString("error="));

		// then
		assertTrue(findUser("admin").isActive());
	}

	@Test
	void shouldLogInAndOutWithForm()
	{
		// given
		createUser("alice", UserStatus.ACTIVE);

		// when
		Cookies session = given().redirects().follow(false)
			.formParam("j_username", "alice").formParam("j_password", PASSWORD)
			.post("/j_security_check")
			.then().statusCode(302).header("Location", endsWith("/admin"))
			.extract().detailedCookies();

		// then
		assertTrue(session.get("quarkus-credential").isHttpOnly());
		assertEquals("Strict", session.get("quarkus-credential").getSameSite());
		given().cookies(session).get("/admin").then().statusCode(200).body(containsString("Your Short URLs"));
		given().cookies(session).redirects().follow(false).post("/logout")
			.then().statusCode(303).cookie("quarkus-credential", equalTo(""));
	}

	@Test
	void shouldShowErrorAfterFailedLogin()
	{
		// given
		String wrongPassword = "wrong";

		// when & then
		given().redirects().follow(false)
			.formParam("j_username", "admin").formParam("j_password", wrongPassword)
			.post("/j_security_check")
			.then().statusCode(303).header("Location", endsWith("/login?error=true"));
		given().get("/login?error=true").then().statusCode(200).body(containsString("Username or password is wrong"));
	}

	@Test
	void shouldShowWaitingPageToPendingUser()
	{
		// given
		createUser("waiting", UserStatus.PENDING);

		// when & then
		as("waiting").header("Accept", "text/html").redirects().follow(false).get("/admin")
			.then().statusCode(303).header("Location", endsWith("/account"));
		as("waiting").get("/account").then().statusCode(200).body(containsString("Waiting for approval"));
	}

	@Test
	void shouldRejectTakenUsernameIgnoringCase()
	{
		// given
		String takenName = "ADMIN";

		// when & then
		register(takenName).then().statusCode(400).body(containsString("already taken"));
	}

	@Test
	void shouldChangePassword()
	{
		// given
		createUser("alice", UserStatus.ACTIVE);
		String newPassword = "truffle-truffle";

		// when
		as("alice").formParam("currentPassword", "wrong").formParam("newPassword", newPassword).post("/account/password").then().statusCode(400);
		as("alice").formParam("currentPassword", PASSWORD).formParam("newPassword", newPassword).post("/account/password").then().statusCode(200);

		// then
		as("alice").get("/account").then().statusCode(401);
		given().auth().preemptive().basic("alice", newPassword).get("/account").then().statusCode(200);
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
	@ValueSource(strings = { "login", "admin" })
	void shouldNotAllowReservedCodes(String code)
	{
		// given
		String user = "alice";
		createUser(user, UserStatus.ACTIVE);

		// when & then
		shorten(user, code).then().statusCode(409);
	}

	// Helper methods

	private static RequestSpecification as(String username)
	{
		return given().auth().preemptive().basic(username, PASSWORD);
	}

	private static RequestSpecification asAdmin()
	{
		return given().auth().preemptive().basic("admin", "admin");
	}

	private static io.restassured.response.Response shorten(String username, String code)
	{
		return as(username).contentType(ContentType.JSON)
			.body("{\"url\":\"https://example.com\",\"customCode\":\"" + code + "\"}")
			.post("/shorten");
	}

	private static io.restassured.response.Response register(String username)
	{
		return given().formParam("username", username)
			.formParam("email", "oink@example.com")
			.formParam("password", PASSWORD)
			.formParam("reason", "Club newsletter")
			.post("/register");
	}

	private User createUser(String username, UserStatus status)
	{
		return QuarkusTransaction.requiringNew().call(() -> {
			User user = new User();
			user.username = username;
			user.displayName = username;
			user.password = BcryptUtil.bcryptHash(PASSWORD);
			user.role = User.USER;
			user.status = status;
			userRepository.persist(user);
			return user;
		});
	}

	private User findUser(String username)
	{
		return QuarkusTransaction.requiringNew().call(() -> userRepository.findByUsername(username).orElseThrow());
	}

	private long countUsers(String username)
	{
		return QuarkusTransaction.requiringNew().call(() -> userRepository.countByUsername(username));
	}
}

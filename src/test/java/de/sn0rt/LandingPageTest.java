package de.sn0rt;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.*;

@QuarkusTest
class LandingPageTest
{
	@Test
	void shouldRenderLandingPage()
	{
		// given
		// no authentication

		// when & then
		given()
			.when()
			.get("/")
			.then()
			.statusCode(200)
			.contentType(ContentType.HTML)
			.body(containsString("sn0rt"))
			.body(containsString("/q/swagger-ui"));
	}

	@Test
	void shouldServeStylesheetWithoutAuthentication()
	{
		// given
		String stylesheet = "/assets/sn0rt.css";

		// when & then
		given()
			.when()
			.get(stylesheet)
			.then()
			.statusCode(200)
			.contentType(containsString("text/css"));
	}

	@Test
	void shouldEscapeShortCodeOnNotFoundPage()
	{
		// given
		String maliciousCode = "<b>oink<b>";

		// when & then
		given()
			.when()
			.get("/{shortCode}", maliciousCode)
			.then()
			.statusCode(404)
			.contentType(ContentType.HTML)
			.body(containsString("Short URL not found"))
			.body(containsString("&lt;b&gt;oink"))
			.body(not(containsString(maliciousCode)));
	}
}

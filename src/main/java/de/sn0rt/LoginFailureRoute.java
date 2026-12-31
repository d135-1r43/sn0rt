package de.sn0rt;

import io.quarkus.security.AuthenticationFailedException;
import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Quarkus answers a failed form login with a bare 401 when proactive
 * authentication is off; show the login page instead.
 */
@ApplicationScoped
public class LoginFailureRoute
{
	void register(@Observes Router router)
	{
		router.post("/j_security_check").failureHandler(this::showLoginError);
	}

	private void showLoginError(RoutingContext context)
	{
		if (context.failure() instanceof AuthenticationFailedException)
		{
			context.response().setStatusCode(303).putHeader("Location", "/login?error=true").end();
		}
		else
		{
			context.next();
		}
	}
}

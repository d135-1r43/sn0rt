package de.sn0rt;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.vertx.http.runtime.security.FormAuthenticationMechanism;
import jakarta.inject.Inject;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.FormParam;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.net.URI;

@Path("/")
@Produces(MediaType.TEXT_HTML)
public class AccountPage
{
	@CheckedTemplate
	public static class Templates
	{
		public static native TemplateInstance login(boolean error, boolean keycloak, boolean registration);

		public static native TemplateInstance register(String error, String username, String email, String reason, boolean open, boolean keycloak);

		public static native TemplateInstance registered(String username);

		public static native TemplateInstance account(Nav nav, User user, String error, String success);
	}

	@Inject
	UserService userService;

	@Inject
	CurrentUser currentUser;

	@Inject
	SecurityIdentity identity;

	@ConfigProperty(name = "sn0rt.keycloak.enabled")
	boolean keycloakEnabled;

	@ConfigProperty(name = "quarkus.http.auth.form.cookie-name", defaultValue = "quarkus-credential")
	String formCookieName;

	@GET
	@Path("/login")
	public TemplateInstance login(@QueryParam("error") boolean error)
	{
		return Templates.login(error, keycloakEnabled, userService.isRegistrationOpen());
	}

	/** Reached only after Keycloak has authenticated the user. */
	@GET
	@Path("/login/keycloak")
	@Authenticated
	public Response loginWithKeycloak()
	{
		NewCookie removeLocalLogin = new NewCookie.Builder(formCookieName).path("/").maxAge(0).build();
		return Response.seeOther(URI.create("/admin")).cookie(removeLocalLogin).build();
	}

	@GET
	@Path("/register")
	public TemplateInstance register()
	{
		return Templates.register(null, null, null, null, userService.isRegistrationOpen(), keycloakEnabled);
	}

	@POST
	@Path("/register")
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	public Response register(@FormParam("username") String username, @FormParam("email") String email, @FormParam("password") String password, @FormParam("reason") String reason)
	{
		try
		{
			userService.register(username, email, password, reason);
			return Response.ok(Templates.registered(username).render()).build();
		}
		catch (BadRequestException e)
		{
			return Response.status(Response.Status.BAD_REQUEST)
				.entity(Templates.register(e.getMessage(), username, email, reason, userService.isRegistrationOpen(), keycloakEnabled).render())
				.build();
		}
	}

	@GET
	@Path("/account")
	@Authenticated
	public TemplateInstance account()
	{
		return Templates.account(currentUser.nav(), currentUser.get(), null, null);
	}

	@POST
	@Path("/account/password")
	@Authenticated
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	public Response changePassword(@FormParam("currentPassword") String currentPassword, @FormParam("newPassword") String newPassword)
	{
		User user = currentUser.get();
		try
		{
			userService.changePassword(user.id, currentPassword, newPassword);
			return Response.ok(Templates.account(currentUser.nav(), user, null, "Password changed").render()).build();
		}
		catch (BadRequestException e)
		{
			return Response.status(Response.Status.BAD_REQUEST)
				.entity(Templates.account(currentUser.nav(), user, e.getMessage(), null).render())
				.build();
		}
	}

	@POST
	@Path("/logout")
	@Authenticated
	public Response logout()
	{
		if (identity.getPrincipal() instanceof JsonWebToken)
		{
			return Response.seeOther(URI.create("/logout/keycloak")).build();
		}
		FormAuthenticationMechanism.logout(identity);
		return Response.seeOther(URI.create("/login")).build();
	}
}

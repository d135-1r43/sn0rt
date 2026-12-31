package de.sn0rt;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.Authenticated;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.net.URI;

@Path("/")
@Produces(MediaType.TEXT_HTML)
@Authenticated
public class AccountPage
{
	@CheckedTemplate
	public static class Templates
	{
		public static native TemplateInstance account(Nav nav, User user, String keycloakAccount);
	}

	@Inject
	CurrentUser currentUser;

	@Inject
	SecurityIdentity identity;

	/** Reached only after Keycloak has authenticated the user. */
	@GET
	@Path("/login")
	public Response login()
	{
		return Response.seeOther(URI.create("/admin")).build();
	}

	@GET
	@Path("/account")
	public TemplateInstance account()
	{
		JsonWebToken token = (JsonWebToken)identity.getPrincipal();
		return Templates.account(currentUser.nav(), currentUser.get(), token.getIssuer() + "/account");
	}

	@POST
	@Path("/logout")
	public Response logout()
	{
		return Response.seeOther(URI.create("/logout/keycloak")).build();
	}
}

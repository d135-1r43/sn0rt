package de.sn0rt;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.net.URI;

/**
 * Sends browsers to a helpful page and gives API clients plain status codes.
 */
public class SecurityExceptionMappers
{
	@ServerExceptionMapper({ UnauthorizedException.class, AuthenticationFailedException.class })
	public Response notLoggedIn(HttpHeaders headers)
	{
		if (isBrowser(headers))
		{
			return Response.seeOther(URI.create("/login")).build();
		}
		return Response.status(Response.Status.UNAUTHORIZED)
			.header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"sn0rt\"")
			.type(MediaType.APPLICATION_JSON)
			.entity(new ShortUrlResource.ErrorResponse("Login required"))
			.build();
	}

	@ServerExceptionMapper
	public Response notAllowed(ForbiddenException exception, HttpHeaders headers)
	{
		if (isBrowser(headers))
		{
			return Response.seeOther(URI.create("/account")).build();
		}
		return Response.status(Response.Status.FORBIDDEN)
			.type(MediaType.APPLICATION_JSON)
			.entity(new ShortUrlResource.ErrorResponse("Your account may not do this. New accounts must be accepted by an admin first."))
			.build();
	}

	private static boolean isBrowser(HttpHeaders headers)
	{
		String accept = headers.getHeaderString(HttpHeaders.ACCEPT);
		return accept != null && accept.contains(MediaType.TEXT_HTML);
	}
}

package de.sn0rt;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriBuilder;

import java.util.List;
import java.util.function.Supplier;

@Path("/admin/users")
@RolesAllowed(User.ADMIN)
@Produces(MediaType.TEXT_HTML)
public class UserAdminPage
{
	@CheckedTemplate
	public static class Templates
	{
		public static native TemplateInstance users(Nav nav, List<User> pending, List<UserWithLinks> users, String error, String success);
	}

	public record UserWithLinks(User user, long links)
	{
	}

	@Inject
	UserRepository repository;

	@Inject
	ShortUrlRepository shortUrlRepository;

	@Inject
	UserService userService;

	@Inject
	CurrentUser currentUser;

	@GET
	public TemplateInstance get(@QueryParam("error") String error, @QueryParam("success") String success)
	{
		List<UserWithLinks> users = repository.listAccepted().stream()
			.map(user -> new UserWithLinks(user, shortUrlRepository.count("owner", user)))
			.toList();
		return Templates.users(currentUser.nav(), repository.listPending(), users, error, success);
	}

	@POST
	@Path("/{id}/accept")
	public Response accept(@PathParam("id") Long id)
	{
		return handle(() -> userService.accept(id).displayName + " can now create short URLs");
	}

	@POST
	@Path("/{id}/reject")
	public Response reject(@PathParam("id") Long id)
	{
		return handle(() -> userService.reject(id).displayName + " was rejected");
	}

	@POST
	@Path("/{id}/block")
	public Response block(@PathParam("id") Long id)
	{
		return handle(() -> userService.block(id).displayName + " is blocked and their short URLs no longer work");
	}

	private static Response handle(Supplier<String> action)
	{
		String type = "success";
		String message;
		try
		{
			message = action.get();
		}
		catch (WebApplicationException e)
		{
			type = "error";
			message = e.getMessage();
		}
		return Response.seeOther(UriBuilder.fromPath("/admin/users").queryParam(type, "{message}").build(message)).build();
	}
}

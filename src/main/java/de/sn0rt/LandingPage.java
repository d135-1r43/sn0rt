package de.sn0rt;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.net.URI;

@Path("/")
public class LandingPage
{
	@Inject
	ShortUrlRepository repository;

	@CheckedTemplate
	public static class Templates
	{
		public static native TemplateInstance index();

		public static native TemplateInstance notFound(String shortCode);
	}

	@GET
	@Produces(MediaType.TEXT_HTML)
	public TemplateInstance getHome()
	{
		return Templates.index();
	}

	@GET
	@Path("/{shortCode}")
	@Transactional
	public Response redirect(@PathParam("shortCode") String shortCode)
	{
		return repository.findRedirectable(shortCode)
			.map(shortUrl -> {
				shortUrl.clickCount++;
				repository.persist(shortUrl);
				return Response.seeOther(URI.create(shortUrl.originalUrl)).build();
			})
			.orElseGet(() -> Response.status(Response.Status.NOT_FOUND)
				.type(MediaType.TEXT_HTML)
				.entity(Templates.notFound(shortCode).render())
				.build());
	}
}

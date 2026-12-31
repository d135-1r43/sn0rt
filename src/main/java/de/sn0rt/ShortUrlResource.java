package de.sn0rt;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;

@Path("/")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed({ User.ADMIN, User.USER })
public class ShortUrlResource
{
	@Inject
	ShortUrlService service;

	@POST
	@Path("/shorten")
	public ShortenResponse shortenUrl(ShortenRequest request)
	{
		ShortUrl shortUrl = service.create(request.url, request.customCode);
		return new ShortenResponse(shortUrl.shortCode, shortUrl.originalUrl);
	}

	@GET
	@Path("/stats/{shortCode}")
	public StatsResponse getStats(@PathParam("shortCode") String shortCode)
	{
		ShortUrl shortUrl = service.get(shortCode);
		return new StatsResponse(shortUrl.shortCode, shortUrl.originalUrl, shortUrl.clickCount, shortUrl.createdAt.toString());
	}

	@PUT
	@Path("/{shortCode}")
	public ShortenResponse updateShortUrl(@PathParam("shortCode") String shortCode, UpdateRequest request)
	{
		ShortUrl shortUrl = service.update(shortCode, request.url);
		return new ShortenResponse(shortUrl.shortCode, shortUrl.originalUrl);
	}

	@DELETE
	@Path("/{shortCode}")
	public void deleteShortUrl(@PathParam("shortCode") String shortCode)
	{
		service.delete(shortCode);
	}

	public static class ShortenRequest
	{
		public String url;
		public String customCode;
	}

	public static class UpdateRequest
	{
		public String url;
	}

	public static class ShortenResponse
	{
		public String shortCode;
		public String originalUrl;

		public ShortenResponse(String shortCode, String originalUrl)
		{
			this.shortCode = shortCode;
			this.originalUrl = originalUrl;
		}
	}

	public static class StatsResponse
	{
		public String shortCode;
		public String originalUrl;
		public Long clickCount;
		public String createdAt;

		public StatsResponse(String shortCode, String originalUrl, Long clickCount, String createdAt)
		{
			this.shortCode = shortCode;
			this.originalUrl = originalUrl;
			this.clickCount = clickCount;
			this.createdAt = createdAt;
		}
	}

	public static class ErrorResponse
	{
		public String error;

		public ErrorResponse(String error)
		{
			this.error = error;
		}
	}
}

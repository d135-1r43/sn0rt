package de.sn0rt;

import io.quarkus.qute.CheckedTemplate;
import io.quarkus.qute.TemplateInstance;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Supplier;

@Path("/admin")
@RolesAllowed({ User.ADMIN, User.USER })
public class AdminPage
{
	@CheckedTemplate
	public static class Templates
	{
		public static native TemplateInstance admin(Nav nav, List<UrlWithQrCode> urls, String error, String success);
	}

	@Inject
	ShortUrlService service;

	@Inject
	CurrentUser currentUser;

	@Inject
	QRCodeService qrCodeService;

	@Inject
	PdfService pdfService;

	@ConfigProperty(name = "sn0rt.base-url")
	String baseUrl;

	@GET
	@Produces(MediaType.TEXT_HTML)
	public TemplateInstance get(@QueryParam("error") String error, @QueryParam("success") String success)
	{
		List<UrlWithQrCode> urls = service.list().stream()
			.map(url -> {
				String fullUrl = baseUrl + "/" + url.shortCode;
				String qrCodeBase64 = qrCodeService.toBase64Image(qrCodeService.generateQrCode(fullUrl), 4, 2);
				return new UrlWithQrCode(url, qrCodeBase64, url.owner == null ? null : url.owner.displayName);
			})
			.toList();
		return Templates.admin(currentUser.nav(), urls, error, success);
	}

	public record UrlWithQrCode(ShortUrl url, String qrCodeBase64, String owner)
	{
	}

	@POST
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	public Response createShortUrl(@FormParam("url") String url, @FormParam("customCode") String customCode)
	{
		return handle(() -> "Short URL created: " + service.create(url, customCode).shortCode);
	}

	@POST
	@Path("/update/{shortCode}")
	@Consumes(MediaType.APPLICATION_FORM_URLENCODED)
	public Response updateShortUrl(@PathParam("shortCode") String shortCode, @FormParam("url") String url)
	{
		return handle(() -> "Short URL updated: " + service.update(shortCode, url).shortCode);
	}

	@POST
	@Path("/delete/{shortCode}")
	public Response deleteShortUrl(@PathParam("shortCode") String shortCode)
	{
		return handle(() -> {
			service.delete(shortCode);
			return "Short URL deleted: " + shortCode;
		});
	}

	@GET
	@Path("/qr/{shortCode}/pdf")
	@Produces("application/pdf")
	public Response downloadQrCodePdf(@PathParam("shortCode") String shortCode)
	{
		ShortUrl shortUrl = service.get(shortCode);
		try
		{
			byte[] pdf = pdfService.generateQrCodePdf(shortUrl, baseUrl + "/" + shortUrl.shortCode);
			return Response.ok(pdf)
				.header("Content-Disposition", "attachment; filename=qr-" + shortCode + ".pdf")
				.build();
		}
		catch (Exception e)
		{
			throw new InternalServerErrorException("Failed to generate PDF", e);
		}
	}

	private static Response handle(Supplier<String> action)
	{
		try
		{
			return redirect("success", action.get());
		}
		catch (WebApplicationException e)
		{
			return redirect("error", e.getMessage());
		}
	}

	private static Response redirect(String type, String message)
	{
		return Response.seeOther(URI.create("/admin?" + type + "=" + URLEncoder.encode(message, StandardCharsets.UTF_8))).build();
	}
}

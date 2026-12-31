package de.sn0rt;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Link operations on behalf of the current user: users only reach their own
 * links, admins reach all.
 */
@ApplicationScoped
public class ShortUrlService
{
	private static final int MAX_URL_LENGTH = 2048;
	private static final Pattern CUSTOM_CODE = Pattern.compile("[A-Za-z0-9_-]{1,64}");
	private static final Set<String> RESERVED_CODES = Set.of("account", "admin", "assets", "j_security_check", "login", "logout", "q", "register", "shorten", "stats");

	@Inject
	ShortUrlRepository repository;

	@Inject
	CurrentUser currentUser;

	@Transactional
	public List<ShortUrl> list()
	{
		User user = currentUser.get();
		return user.isAdmin() ? repository.listNewestFirst() : repository.listNewestFirst(user);
	}

	@Transactional
	public ShortUrl create(String url, String customCode)
	{
		String target = validateUrl(url);
		String shortCode;
		if (customCode != null && !customCode.isBlank())
		{
			shortCode = customCode.strip();
			if (!CUSTOM_CODE.matcher(shortCode).matches())
			{
				throw error(Response.Status.BAD_REQUEST, "Custom code may only contain letters, digits, dashes and underscores");
			}
			if (RESERVED_CODES.contains(shortCode) || repository.existsByShortCode(shortCode))
			{
				throw error(Response.Status.CONFLICT, "Custom code already exists");
			}
		}
		else
		{
			do
			{
				shortCode = UUID.randomUUID().toString().substring(0, 8);
			} while (repository.existsByShortCode(shortCode));
		}

		ShortUrl shortUrl = new ShortUrl(shortCode, target);
		shortUrl.owner = currentUser.get();
		repository.persist(shortUrl);
		return shortUrl;
	}

	@Transactional
	public ShortUrl get(String shortCode)
	{
		User user = currentUser.get();
		return repository.findByShortCode(shortCode)
			.filter(shortUrl -> user.isAdmin() || shortUrl.isOwnedBy(user))
			.orElseThrow(() -> error(Response.Status.NOT_FOUND, "Short URL not found"));
	}

	@Transactional
	public ShortUrl update(String shortCode, String url)
	{
		String target = validateUrl(url);
		ShortUrl shortUrl = get(shortCode);
		shortUrl.originalUrl = target;
		return shortUrl;
	}

	@Transactional
	public void delete(String shortCode)
	{
		repository.delete(get(shortCode));
	}

	private static String validateUrl(String url)
	{
		if (url == null || url.isBlank())
		{
			throw error(Response.Status.BAD_REQUEST, "URL is required");
		}
		String target = url.strip();
		if (target.length() > MAX_URL_LENGTH || !isWebUrl(target))
		{
			throw error(Response.Status.BAD_REQUEST, "URL must be a valid http or https address");
		}
		return target;
	}

	private static boolean isWebUrl(String url)
	{
		try
		{
			URI uri = URI.create(url);
			return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) && uri.getRawAuthority() != null;
		}
		catch (IllegalArgumentException e)
		{
			return false;
		}
	}

	private static WebApplicationException error(Response.Status status, String message)
	{
		return new WebApplicationException(message, Response.status(status)
			.type(MediaType.APPLICATION_JSON)
			.entity(new ShortUrlResource.ErrorResponse(message))
			.build());
	}
}

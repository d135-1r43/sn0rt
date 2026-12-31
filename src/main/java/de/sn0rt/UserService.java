package de.sn0rt;

import io.quarkus.elytron.security.common.BcryptUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Pattern;

@ApplicationScoped
public class UserService
{
	private static final Pattern USERNAME = Pattern.compile("[A-Za-z0-9._-]{3,40}");
	private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
	private static final int MIN_PASSWORD_LENGTH = 12;
	private static final int MAX_BCRYPT_BYTES = 72;

	@Inject
	UserRepository repository;

	@ConfigProperty(name = "sn0rt.registration.enabled")
	boolean registrationEnabled;

	@ConfigProperty(name = "sn0rt.registration.max-pending")
	long maxPending;

	public boolean isRegistrationOpen()
	{
		return registrationEnabled && repository.countPending() < maxPending;
	}

	@Transactional
	public User register(String username, String email, String password, String reason)
	{
		require(isRegistrationOpen(), "Registration is closed right now. Please try again later.");
		require(username != null && USERNAME.matcher(username).matches(), "Username must be 3 to 40 letters, digits, dots, dashes or underscores.");
		require(email != null && email.length() <= 255 && EMAIL.matcher(email).matches(), "Enter a valid email address.");
		require(reason != null && !reason.isBlank() && reason.length() <= 500, "Tell us in up to 500 characters what you will use sn0rt for.");
		requireValidPassword(password);
		require(!repository.existsByUsernameIgnoreCase(username), "This username is already taken.");

		User user = new User();
		user.username = username;
		user.displayName = username;
		user.email = email;
		user.reason = reason.strip();
		user.password = BcryptUtil.bcryptHash(password);
		user.role = User.USER;
		repository.persist(user);
		return user;
	}

	@Transactional
	public User findOrCreateKeycloakUser(JsonWebToken token)
	{
		String subject = token.getIssuer() + "|" + token.getSubject();
		return repository.findByOidcSubject(subject).orElseGet(() -> {
			User user = new User();
			user.oidcSubject = subject;
			// the colon keeps these apart from local usernames, so accounts can
			// never merge
			user.username = "keycloak:" + UUID.randomUUID();
			user.password = BcryptUtil.bcryptHash(UUID.randomUUID().toString());
			user.displayName = token.getName();
			user.email = token.getClaim("email");
			user.role = User.USER;
			repository.persist(user);
			return user;
		});
	}

	@Transactional
	public User accept(Long id)
	{
		User user = findManageable(id);
		user.status = UserStatus.ACTIVE;
		return user;
	}

	@Transactional
	public User block(Long id)
	{
		User user = findManageable(id);
		user.status = UserStatus.BLOCKED;
		return user;
	}

	@Transactional
	public User reject(Long id)
	{
		User user = findManageable(id);
		require(user.status == UserStatus.PENDING, "Only waiting accounts can be rejected.");
		if (user.isKeycloak())
		{
			// deleting would put them back in the queue on their next login
			user.status = UserStatus.BLOCKED;
		}
		else
		{
			repository.delete(user);
		}
		return user;
	}

	@Transactional
	public void changePassword(Long id, String currentPassword, String newPassword)
	{
		User user = repository.findById(id);
		require(!user.isKeycloak(), "Change your password in Keycloak.");
		require(currentPassword != null && BcryptUtil.matches(currentPassword, user.password), "Your current password is wrong.");
		requireValidPassword(newPassword);
		user.password = BcryptUtil.bcryptHash(newPassword);
	}

	private User findManageable(Long id)
	{
		User user = repository.findByIdOptional(id).orElseThrow(() -> new NotFoundException("User not found"));
		require(!user.isAdmin(), "Admin accounts can't be changed here.");
		return user;
	}

	private static void requireValidPassword(String password)
	{
		require(password != null && password.length() >= MIN_PASSWORD_LENGTH, "Password must have at least 12 characters.");
		require(password.getBytes(StandardCharsets.UTF_8).length <= MAX_BCRYPT_BYTES, "Password is too long (72 bytes at most).");
	}

	private static void require(boolean condition, String message)
	{
		if (!condition)
		{
			throw new BadRequestException(message);
		}
	}
}

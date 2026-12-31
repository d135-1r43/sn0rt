package de.sn0rt;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.Optional;

@ApplicationScoped
public class UserService
{
	@Inject
	UserRepository repository;

	/**
	 * Keycloak decides who is an admin; everyone else waits until an admin
	 * accepts them.
	 */
	@Transactional
	public User findOrCreate(JsonWebToken token, boolean admin)
	{
		String subject = token.getIssuer() + "|" + token.getSubject();
		User user = repository.findByOidcSubject(subject)
			.or(() -> admin ? repository.findAdminWithoutLogin() : Optional.empty())
			.orElseGet(User::new);

		user.oidcSubject = subject;
		user.displayName = token.getName();
		user.role = admin ? User.ADMIN : User.USER;
		if (admin)
		{
			user.status = UserStatus.ACTIVE;
		}
		if (token.containsClaim("email"))
		{
			user.email = token.getClaim("email");
		}
		if (token.containsClaim("reason"))
		{
			user.reason = token.getClaim("reason");
		}
		if (!repository.isPersistent(user))
		{
			repository.persist(user);
		}
		return user;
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

	/**
	 * Blocks, because a deleted user would be back in the queue on the next
	 * login.
	 */
	@Transactional
	public User reject(Long id)
	{
		User user = findManageable(id);
		require(user.status == UserStatus.PENDING, "Only waiting accounts can be rejected.");
		user.status = UserStatus.BLOCKED;
		return user;
	}

	private User findManageable(Long id)
	{
		User user = repository.findByIdOptional(id).orElseThrow(() -> new NotFoundException("User not found"));
		require(!user.isAdmin(), "Admin accounts are managed in Keycloak.");
		return user;
	}

	private static void require(boolean condition, String message)
	{
		if (!condition)
		{
			throw new BadRequestException(message);
		}
	}
}

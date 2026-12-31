package de.sn0rt;

import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.control.ActivateRequestContext;
import jakarta.inject.Inject;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Takes roles only from the database, never from the token, and grants none
 * until an admin has accepted the account.
 */
@ApplicationScoped
public class DatabaseRolesAugmentor implements SecurityIdentityAugmentor
{
	@Inject
	Roles roles;

	@Override
	public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context)
	{
		if (identity.isAnonymous())
		{
			return Uni.createFrom().item(identity);
		}
		return context.runBlocking(() -> roles.apply(identity));
	}

	@ApplicationScoped
	static class Roles
	{
		@Inject
		UserRepository repository;

		@Inject
		UserService userService;

		@ActivateRequestContext
		SecurityIdentity apply(SecurityIdentity identity)
		{
			User user = identity.getPrincipal() instanceof JsonWebToken token
				? userService.findOrCreateKeycloakUser(token)
				: repository.findByUsername(identity.getPrincipal().getName()).orElseThrow();

			QuarkusSecurityIdentity.Builder builder = QuarkusSecurityIdentity.builder()
				.setPrincipal(identity.getPrincipal())
				.addCredentials(identity.getCredentials())
				.addAttributes(identity.getAttributes())
				.addAttribute(CurrentUser.USER_ID, user.id);
			if (user.isActive())
			{
				builder.addRole(user.role);
			}
			return builder.build();
		}
	}
}

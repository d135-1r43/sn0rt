package de.sn0rt;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserRepository implements PanacheRepository<User>
{
	public Optional<User> findByOidcSubject(String oidcSubject)
	{
		return find("oidcSubject", oidcSubject).firstResultOptional();
	}

	/** The admin from before Keycloak was the only login. */
	public Optional<User> findAdminWithoutLogin()
	{
		return find("role = ?1 and oidcSubject is null order by id", User.ADMIN).firstResultOptional();
	}

	public List<User> listPending()
	{
		return list("status", Sort.ascending("createdAt"), UserStatus.PENDING);
	}

	public List<User> listAccepted()
	{
		return list("status != ?1", Sort.ascending("displayName"), UserStatus.PENDING);
	}

	public long countPending()
	{
		return count("status", UserStatus.PENDING);
	}
}

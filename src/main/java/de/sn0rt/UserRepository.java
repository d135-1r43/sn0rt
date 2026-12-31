package de.sn0rt;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import io.quarkus.panache.common.Sort;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserRepository implements PanacheRepository<User>
{
	public Optional<User> findByUsername(String username)
	{
		return find("username", username).firstResultOptional();
	}

	public Optional<User> findByOidcSubject(String oidcSubject)
	{
		return find("oidcSubject", oidcSubject).firstResultOptional();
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

	public long countByUsername(String username)
	{
		return count("username", username);
	}

	public boolean existsByUsernameIgnoreCase(String username)
	{
		return count("lower(username) = lower(?1)", username) > 0;
	}
}

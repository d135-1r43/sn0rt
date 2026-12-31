package de.sn0rt;

import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;

@RequestScoped
public class CurrentUser
{
	static final String USER_ID = "sn0rt.user-id";

	@Inject
	SecurityIdentity identity;

	@Inject
	UserRepository repository;

	public User get()
	{
		return repository.findById(identity.<Long> getAttribute(USER_ID));
	}

	public Nav nav()
	{
		User user = get();
		return new Nav(user.displayName, user.isActive(), user.isAdmin(), user.isAdmin() ? repository.countPending() : 0);
	}
}

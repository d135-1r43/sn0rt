package de.sn0rt;

import io.quarkus.hibernate.orm.panache.PanacheRepository;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ShortUrlRepository implements PanacheRepository<ShortUrl>
{
	public Optional<ShortUrl> findByShortCode(String shortCode)
	{
		return find("shortCode", shortCode).firstResultOptional();
	}

	public boolean existsByShortCode(String shortCode)
	{
		return count("shortCode", shortCode) > 0;
	}

	/** Finds only links that may redirect: those of blocked users don't. */
	public Optional<ShortUrl> findRedirectable(String shortCode)
	{
		return find("select s from ShortUrl s left join s.owner o where s.shortCode = ?1 and (o is null or o.status = ?2)", shortCode, UserStatus.ACTIVE).firstResultOptional();
	}

	public List<ShortUrl> listNewestFirst()
	{
		return list("from ShortUrl s left join fetch s.owner order by s.createdAt desc");
	}

	public List<ShortUrl> listNewestFirst(User owner)
	{
		return list("from ShortUrl s left join fetch s.owner where s.owner = ?1 order by s.createdAt desc", owner);
	}
}

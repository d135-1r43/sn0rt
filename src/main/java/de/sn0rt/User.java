package de.sn0rt;

import io.quarkus.hibernate.orm.panache.PanacheEntity;
import io.quarkus.security.jpa.Password;
import io.quarkus.security.jpa.Roles;
import io.quarkus.security.jpa.UserDefinition;
import io.quarkus.security.jpa.Username;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@UserDefinition
public class User extends PanacheEntity
{
	public static final String ADMIN = "admin";
	public static final String USER = "user";

	@Username
	@Column(unique = true)
	public String username;

	@Password
	public String password;

	@Roles
	public String role;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	public UserStatus status = UserStatus.PENDING;

	@Column(nullable = false)
	public LocalDateTime createdAt = LocalDateTime.now();

	public String displayName;

	public String email;

	@Column(length = 500)
	public String reason;

	@Column(unique = true, length = 512)
	public String oidcSubject;

	public boolean isAdmin()
	{
		return ADMIN.equals(role);
	}

	public boolean isActive()
	{
		return status == UserStatus.ACTIVE;
	}

	public boolean isKeycloak()
	{
		return oidcSubject != null;
	}
}

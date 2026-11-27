package com.rpa.infojobs.repository;

import com.rpa.infojobs.model.User;
import com.rpa.infojobs.model.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByInfojobsEmailIgnoreCase(String infojobsEmail);

    List<User> findAllByActiveTrueAndRoleIn(Collection<UserRole> roles);

    @Modifying(clearAutomatically = true)
    @Query("update User u set u.lastLogin = :lastLogin where u.id = :id")
    int updateLastLogin(@Param("id") UUID id, @Param("lastLogin") LocalDateTime lastLogin);
}

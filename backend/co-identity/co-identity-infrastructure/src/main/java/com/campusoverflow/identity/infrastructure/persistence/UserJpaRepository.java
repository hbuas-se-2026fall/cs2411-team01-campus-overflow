package com.campusoverflow.identity.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserJpaRepository extends JpaRepository<UserJpaEntity, Long> {
    Optional<UserJpaEntity> findByUsername(String username);

    Optional<UserJpaEntity> findByDisplayName(String displayName);

    boolean existsByUsername(String username);

    boolean existsByDisplayName(String displayName);

    boolean existsByEmailHash(String emailHash);

    Page<UserJpaEntity> findByVerified(boolean verified, Pageable pageable);

    @Query("""
            select u from UserJpaEntity u
            where u.status = 'ACTIVE'
              and (lower(u.displayName) like lower(concat('%', :keyword, '%'))
                   or lower(u.username) like lower(concat('%', :keyword, '%')))
            order by u.displayName
            """)
    List<UserJpaEntity> searchActive(@Param("keyword") String keyword, Pageable pageable);
}

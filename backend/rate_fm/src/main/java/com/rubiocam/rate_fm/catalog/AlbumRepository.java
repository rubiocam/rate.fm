package com.rubiocam.rate_fm.catalog;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AlbumRepository extends JpaRepository<Album, Long> {

    @Query("select a.id from Album a where a.releaseGroupMbid = :mbid")
    Optional<Long> findIdByReleaseGroupMbid(UUID mbid);

    Optional<Album> findByReleaseGroupMbid(UUID mbid);
}

package com.rubiocam.rate_fm.catalog;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "albums")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Album {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private UUID releaseGroupMbid;
    private UUID releaseMbid;
    private String title;
    private String artistCredit;
    private String primaryType;
    private String releaseDate;
    private Instant importedAt;

    @OneToMany(mappedBy = "album", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("discNumber ASC, position ASC")
    private List<Track> tracks = new ArrayList<>();

    public Album(UUID releaseGroupMbid, UUID releaseMbid, String title, String artistCredit,
                 String primaryType, String releaseDate) {
        this.releaseGroupMbid = releaseGroupMbid;
        this.releaseMbid = releaseMbid;
        this.title = title;
        this.artistCredit = artistCredit;
        this.primaryType = primaryType;
        this.releaseDate = releaseDate;
        this.importedAt = Instant.now();
    }

    public void addTrack(UUID recordingMbid, int discNumber, int position, String title, Integer lengthMs) {
        tracks.add(new Track(this, recordingMbid, discNumber, position, title, lengthMs));
    }

    public String coverUrl() {
        return coverUrl(releaseGroupMbid);
    }

    public static String coverUrl(UUID releaseGroupMbid) {
        return "https://coverartarchive.org/release-group/" + releaseGroupMbid + "/front-250";
    }
}

package com.rubiocam.rate_fm.catalog;

import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "tracks")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Track {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "album_id")
    private Album album;

    private UUID recordingMbid;
    private int discNumber;
    private int position;
    private String title;
    private Integer lengthMs;

    Track(Album album, UUID recordingMbid, int discNumber, int position, String title, Integer lengthMs) {
        this.album = album;
        this.recordingMbid = recordingMbid;
        this.discNumber = discNumber;
        this.position = position;
        this.title = title;
        this.lengthMs = lengthMs;
    }
}

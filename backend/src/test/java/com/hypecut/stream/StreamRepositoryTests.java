package com.hypecut.stream;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * JPA slice test: only entities, repositories and the DataSource are loaded (no web layer, no Redis usage).
 * Each test runs in a transaction that is rolled back at the end, so tests don't leak data into each other.
 */
@DataJpaTest
@Import(TestcontainersConfiguration.class)
class StreamRepositoryTests {

    @Autowired
    private StreamRepository repository;

    @Autowired
    private TestEntityManager em;

    @Test
    void savesStreamAndGeneratesIdAndTimestamps() {
        Stream saved = repository.save(new Stream(Platform.TWITCH, SourceType.LIVE, "some_channel", "Late night stream"));
        flushAndClear();

        Stream reloaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getId().version()).as("UUID version").isEqualTo(7);
        assertThat(reloaded.getPlatform()).isEqualTo(Platform.TWITCH);
        assertThat(reloaded.getSourceType()).isEqualTo(SourceType.LIVE);
        assertThat(reloaded.getExternalId()).isEqualTo("some_channel");
        assertThat(reloaded.getTitle()).isEqualTo("Late night stream");
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getUpdatedAt()).isNotNull();
    }

    @Test
    void findsStreamByItsNaturalKey() {
        repository.save(new Stream(Platform.YOUTUBE, SourceType.VOD, "dQw4w9WgXcQ", null));
        flushAndClear();

        assertThat(repository.findByOwnerIdIsNullAndPlatformAndSourceTypeAndExternalId(Platform.YOUTUBE, SourceType.VOD, "dQw4w9WgXcQ"))
                .isPresent();
        assertThat(repository.findByOwnerIdIsNullAndPlatformAndSourceTypeAndExternalId(Platform.YOUTUBE, SourceType.LIVE, "dQw4w9WgXcQ"))
                .as("same external id but different source type")
                .isEmpty();
    }

    @Test
    void renamePersistsWithoutExplicitSave() {
        UUID id = repository.save(new Stream(Platform.TWITCH, SourceType.VOD, "123456", "Old title")).getId();
        flushAndClear();

        // A managed entity is tracked by Hibernate: changes are written on flush (dirty checking).
        repository.findById(id).orElseThrow().rename("New title");
        flushAndClear();

        assertThat(repository.findById(id).orElseThrow().getTitle()).isEqualTo("New title");
    }

    @Test
    void entitiesWithoutIdAreNeverEqual() {
        var a = new Stream(Platform.TWITCH, SourceType.LIVE, "same", null);
        var b = new Stream(Platform.TWITCH, SourceType.LIVE, "same", null);

        assertThat(a).isNotEqualTo(b).isEqualTo(a);
    }

    /**
     * flush: send pending SQL to the database. clear: empty Hibernate's first-level cache.
     * Without clear(), findById would return the in-memory object and never hit PostgreSQL.
     */
    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}

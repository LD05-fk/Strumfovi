package hr.fer.artconnect.admin.domain;

import hr.fer.artconnect.admin.web.HiddenContentType;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HiddenContentRepository {
    private static final String HIDDEN_CONTENT = """
            SELECT 'OPPORTUNITY' AS type, opportunity.id, opportunity.title,
                   owner.id AS owner_id, owner.display_name AS owner_display_name,
                   owner.avatar_url AS owner_avatar_url, owner.status = 'DELETED' AS owner_deleted,
                   opportunity.hidden_at
            FROM opportunities opportunity
            JOIN users owner ON owner.id = opportunity.organizer_id
            WHERE opportunity.hidden_by_admin = true
            UNION ALL
            SELECT 'ARTWORK' AS type, artwork.id, artwork.title,
                   owner.id AS owner_id, owner.display_name AS owner_display_name,
                   owner.avatar_url AS owner_avatar_url, owner.status = 'DELETED' AS owner_deleted,
                   artwork.hidden_at
            FROM artworks artwork
            JOIN users owner ON owner.id = artwork.artist_id
            WHERE artwork.hidden_by_admin = true
            """;

    private final JdbcTemplate jdbc;

    public HiddenContentRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<HiddenContentRow> findHiddenContent(HiddenContentType type, Pageable pageable) {
        String from = " FROM (" + HIDDEN_CONTENT + ") hidden_content";
        String filter = type == null ? "" : " WHERE type = ?";
        List<Object> filterParameters = new ArrayList<>();
        if (type != null) {
            filterParameters.add(type.name());
        }

        Long total = jdbc.queryForObject("SELECT COUNT(*)" + from + filter,
                Long.class, filterParameters.toArray());
        List<Object> pageParameters = new ArrayList<>(filterParameters);
        pageParameters.add(pageable.getPageSize());
        pageParameters.add(pageable.getOffset());
        List<HiddenContentRow> content = jdbc.query(
                "SELECT *" + from + filter + " ORDER BY hidden_at DESC, type ASC, id ASC LIMIT ? OFFSET ?",
                (result, rowNumber) -> new HiddenContentRow(
                        HiddenContentType.valueOf(result.getString("type")),
                        result.getObject("id", UUID.class),
                        result.getString("title"),
                        result.getObject("owner_id", UUID.class),
                        result.getString("owner_display_name"),
                        result.getString("owner_avatar_url"),
                        result.getBoolean("owner_deleted"),
                        result.getObject("hidden_at", OffsetDateTime.class)),
                pageParameters.toArray());

        return new PageImpl<>(content, pageable, total);
    }
}

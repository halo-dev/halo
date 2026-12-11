package run.halo.app.notification.store;

import static org.springframework.data.relational.core.query.Criteria.where;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;

/**
 * R2DBC implementation of {@link NotificationStore}.
 *
 * @since 2.28.0
 */
@Repository
@RequiredArgsConstructor
public class R2dbcNotificationStore implements NotificationStore {

    static final int MAX_TITLE_LENGTH = 512;
    static final int IN_CLAUSE_BATCH_SIZE = 500;

    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("created_at"), Sort.Order.desc("name"));

    private static final Map<String, String> SORT_COLUMN_MAP = Map.of(
            "createdAt", "created_at",
            "created_at", "created_at",
            "metadata.creationTimestamp", "created_at",
            "lastReadAt", "last_read_at",
            "last_read_at", "last_read_at",
            "spec.lastReadAt", "last_read_at",
            "unread", "unread",
            "spec.unread", "unread",
            "name", "name",
            "metadata.name", "name");

    private final R2dbcEntityOperations entityOperations;

    @Override
    public Mono<NotificationRecord> insert(NotificationRecord record) {
        Assert.notNull(record, "NotificationRecord must not be null");
        if (StringUtils.isBlank(record.getName())) {
            record.setName(UUID.randomUUID().toString());
        }
        record.setTitle(StringUtils.abbreviate(StringUtils.defaultString(record.getTitle()), MAX_TITLE_LENGTH));
        if (record.getCreatedAt() == null) {
            record.setCreatedAt(Instant.now());
        }
        return entityOperations.insert(record);
    }

    @Override
    public Mono<NotificationRecord> findByName(String name) {
        if (StringUtils.isBlank(name)) {
            return Mono.empty();
        }
        return entityOperations.selectOne(Query.query(where("name").is(name)), NotificationRecord.class);
    }

    @Override
    public Mono<NotificationRecord> findByNameAndRecipient(String name, String recipient) {
        if (StringUtils.isBlank(name) || StringUtils.isBlank(recipient)) {
            return Mono.empty();
        }
        var criteria = where("name").is(name).and("recipient").is(recipient);
        return entityOperations.selectOne(Query.query(criteria), NotificationRecord.class);
    }

    @Override
    public Mono<ListResult<NotificationRecord>> listByRecipient(
            String recipient, @Nullable Boolean unread, @Nullable String reasonType, PageRequest pageRequest) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.notNull(pageRequest, "PageRequest must not be null");

        var criteria = buildRecipientCriteria(recipient, unread, reasonType);
        var countQuery = Query.query(criteria);
        var sort = resolveSort(pageRequest.getSort());
        var selectQuery = Query.query(criteria).sort(sort);

        int page = Math.max(0, pageRequest.getPageNumber());
        int size = Math.max(0, pageRequest.getPageSize());
        if (page > 0 && size > 0) {
            selectQuery = selectQuery.limit(size).offset((long) (page - 1) * size);
        }

        final var finalSelectQuery = selectQuery;
        return entityOperations.count(countQuery, NotificationRecord.class).flatMap(total -> {
            if (total == 0L) {
                return Mono.just(new ListResult<>(page, size, 0L, List.of()));
            }
            return entityOperations
                    .select(finalSelectQuery, NotificationRecord.class)
                    .collectList()
                    .map(items -> new ListResult<>(page, size, total, items));
        });
    }

    @Override
    public Mono<Long> countByRecipient(String recipient, boolean unread) {
        Assert.hasText(recipient, "Recipient must not be blank");
        var query = Query.query(where("recipient").is(recipient).and("unread").is(unread));
        return entityOperations.count(query, NotificationRecord.class);
    }

    @Override
    public Mono<Long> markAsRead(String recipient, String name, Instant readAt) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(name, "Notification name must not be blank");
        Assert.notNull(readAt, "readAt must not be null");
        var query = Query.query(where("name")
                .is(name)
                .and("recipient")
                .is(recipient)
                .and("unread")
                .is(true));
        var update = Update.update("unread", false).set("last_read_at", readAt);
        return entityOperations.update(query, update, NotificationRecord.class);
    }

    @Override
    public Mono<Long> markSpecifiedAsRead(String recipient, Collection<String> names, Instant readAt) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.notNull(readAt, "readAt must not be null");
        if (CollectionUtils.isEmpty(names)) {
            return Mono.just(0L);
        }
        var distinctNames =
                names.stream().filter(StringUtils::isNotBlank).distinct().toList();
        if (distinctNames.isEmpty()) {
            return Mono.just(0L);
        }
        var update = Update.update("unread", false).set("last_read_at", readAt);
        return Flux.fromIterable(distinctNames)
                .buffer(IN_CLAUSE_BATCH_SIZE)
                .concatMap(batch -> {
                    var query = Query.query(where("recipient")
                            .is(recipient)
                            .and("name")
                            .in(batch)
                            .and("unread")
                            .is(true));
                    return entityOperations.update(query, update, NotificationRecord.class);
                })
                .reduce(0L, Long::sum);
    }

    @Override
    public Mono<Long> markAllAsRead(String recipient, Instant readAt) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.notNull(readAt, "readAt must not be null");
        var query = Query.query(where("recipient").is(recipient).and("unread").is(true));
        var update = Update.update("unread", false).set("last_read_at", readAt);
        return entityOperations.update(query, update, NotificationRecord.class);
    }

    @Override
    public Mono<Long> deleteByNameAndRecipient(String recipient, String name) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(name, "Notification name must not be blank");
        var query = Query.query(where("name").is(name).and("recipient").is(recipient));
        return entityOperations.delete(query, NotificationRecord.class);
    }

    @Override
    public Mono<Long> deleteAllByRecipient(String recipient, @Nullable Boolean unread) {
        Assert.hasText(recipient, "Recipient must not be blank");
        var criteria = buildRecipientCriteria(recipient, unread, null);
        return entityOperations.delete(Query.query(criteria), NotificationRecord.class);
    }

    @Override
    public Mono<Long> deleteReadCreatedBefore(Instant threshold, int batchSize) {
        Assert.notNull(threshold, "Threshold must not be null");
        Assert.isTrue(batchSize > 0, "Batch size must be positive");
        return Flux.defer(() -> deleteExpiredBatch(threshold, batchSize))
                .expand(deleted -> deleted >= batchSize ? deleteExpiredBatch(threshold, batchSize) : Mono.empty())
                .reduce(0L, Long::sum);
    }

    private Mono<Long> deleteExpiredBatch(Instant threshold, int batchSize) {
        var selectQuery = Query.query(
                        where("unread").is(false).and("created_at").lessThan(threshold))
                .columns("name")
                .sort(Sort.by(Sort.Order.asc("created_at"), Sort.Order.asc("name")))
                .limit(batchSize);
        return entityOperations
                .select(selectQuery, NotificationRecord.class)
                .map(NotificationRecord::getName)
                .collectList()
                .flatMap(names -> {
                    if (names.isEmpty()) {
                        return Mono.just(0L);
                    }
                    var deleteQuery = Query.query(where("name").in(names));
                    return entityOperations.delete(deleteQuery, NotificationRecord.class);
                });
    }

    private Criteria buildRecipientCriteria(String recipient, @Nullable Boolean unread, @Nullable String reasonType) {
        var criteria = where("recipient").is(recipient);
        if (unread != null) {
            criteria = criteria.and("unread").is(unread);
        }
        if (StringUtils.isNotBlank(reasonType)) {
            criteria = criteria.and("reason_type").is(reasonType);
        }
        return criteria;
    }

    static Sort resolveSort(@Nullable Sort requestedSort) {
        if (requestedSort == null || requestedSort.isUnsorted()) {
            return DEFAULT_SORT;
        }
        List<Sort.Order> mappedOrders = new ArrayList<>();
        boolean hasNameOrder = false;
        for (Sort.Order order : requestedSort) {
            var column = SORT_COLUMN_MAP.get(order.getProperty());
            if (column == null) {
                continue;
            }
            if ("name".equals(column)) {
                hasNameOrder = true;
            }
            mappedOrders.add(new Sort.Order(order.getDirection(), column));
        }
        if (mappedOrders.isEmpty()) {
            return DEFAULT_SORT;
        }
        if (!hasNameOrder) {
            mappedOrders.add(Sort.Order.desc("name"));
        }
        return Sort.by(mappedOrders);
    }
}

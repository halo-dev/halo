package run.halo.app.extension.index.query;

import java.util.Collection;

/**
 * Package-local bridge that dispatches Halo's package-private {@link Condition} record hierarchy to a public
 * {@link ConditionHandler} without widening visibility in the public {@code api} module.
 */
public final class ConditionDispatcher {

    private ConditionDispatcher() {}

    public static <R> R dispatch(Condition condition, ConditionHandler<R> handler) {
        return switch (condition) {
            case EmptyCondition ignored -> handler.onEmpty();
            case And(var left, var right) -> handler.onAnd(left, right);
            case AndCondition(var left, var right) -> handler.onAnd(left, right);
            case OrCondition(var left, var right) -> handler.onOr(left, right);
            case NotCondition(var inner) -> {
                if (inner instanceof EmptyCondition) {
                    yield handler.onNone();
                }
                yield dispatch(inner.not(), handler);
            }
            case EqualCondition(var indexName, var key) -> handler.onEqual(indexName, key);
            case NotEqualCondition(var indexName, var key) -> handler.onNotEqual(indexName, key);
            case InCondition(var indexName, var keys) -> handler.onIn(indexName, keys);
            case NotInCondition(var indexName, var keys) -> handler.onNotIn(indexName, keys);
            case LessThanCondition(var indexName, var upperBound, var inclusive) ->
                handler.onLessThan(indexName, upperBound, inclusive);
            case GreaterThanCondition(var indexName, var lowerBound, var inclusive) ->
                handler.onGreaterThan(indexName, lowerBound, inclusive);
            case BetweenCondition bc ->
                handler.onBetween(bc.indexName(), bc.fromKey(), bc.fromInclusive(), bc.toKey(), bc.toInclusive());
            case NotBetweenCondition nbc ->
                handler.onNotBetween(
                        nbc.indexName(), nbc.fromKey(), nbc.fromInclusive(), nbc.toKey(), nbc.toInclusive());
            case IsNullCondition(var indexName) -> handler.onIsNull(indexName);
            case IsNotNullCondition(var indexName) -> handler.onIsNotNull(indexName);
            case StringContainsCondition(var indexName, var keyword) -> handler.onStringContains(indexName, keyword);
            case StringNotContainsCondition(var indexName, var keyword) ->
                handler.onStringNotContains(indexName, keyword);
            case StringStartsWithCondition(var indexName, var prefix) -> handler.onStringStartsWith(indexName, prefix);
            case StringNotStartsWithCondition(var indexName, var prefix) ->
                handler.onStringNotStartsWith(indexName, prefix);
            case StringEndsWithCondition(var indexName, var suffix) -> handler.onStringEndsWith(indexName, suffix);
            case StringNotEndsWithCondition(var indexName, var suffix) ->
                handler.onStringNotEndsWith(indexName, suffix);
            case AllCondition(var indexName) -> handler.onAll(indexName);
            case NoneCondition(var indexName) -> handler.onNone(indexName);
            case LabelExistsCondition(var labelKey) -> handler.onLabelExists(labelKey);
            case LabelNotExistsCondition(var labelKey) -> handler.onLabelNotExists(labelKey);
            case LabelEqualsCondition(var labelKey, var labelValue) -> handler.onLabelEquals(labelKey, labelValue);
            case LabelNotEqualsCondition(var labelKey, var labelValue) ->
                handler.onLabelNotEquals(labelKey, labelValue);
            case LabelInCondition(var labelKey, var labelValues) -> handler.onLabelIn(labelKey, labelValues);
            case LabelNotInCondition(var labelKey, var labelValues) -> handler.onLabelNotIn(labelKey, labelValues);
            default -> throw new IllegalArgumentException("Unsupported condition: " + condition);
        };
    }

    public interface ConditionHandler<R> {

        R onEmpty();

        R onNone();

        R onAnd(Condition left, Condition right);

        R onOr(Condition left, Condition right);

        R onEqual(String fieldName, Object key);

        R onNotEqual(String fieldName, Object key);

        R onIn(String fieldName, Collection<Object> keys);

        R onNotIn(String fieldName, Collection<Object> keys);

        R onLessThan(String fieldName, Object upperBound, boolean inclusive);

        R onGreaterThan(String fieldName, Object lowerBound, boolean inclusive);

        R onBetween(String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive);

        R onNotBetween(String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive);

        R onIsNull(String fieldName);

        R onIsNotNull(String fieldName);

        R onStringContains(String fieldName, String keyword);

        R onStringNotContains(String fieldName, String keyword);

        R onStringStartsWith(String fieldName, String prefix);

        R onStringNotStartsWith(String fieldName, String prefix);

        R onStringEndsWith(String fieldName, String suffix);

        R onStringNotEndsWith(String fieldName, String suffix);

        R onAll(String fieldName);

        R onNone(String fieldName);

        R onLabelExists(String labelKey);

        R onLabelNotExists(String labelKey);

        R onLabelEquals(String labelKey, String labelValue);

        R onLabelNotEquals(String labelKey, String labelValue);

        R onLabelIn(String labelKey, Collection<String> labelValues);

        R onLabelNotIn(String labelKey, Collection<String> labelValues);
    }
}

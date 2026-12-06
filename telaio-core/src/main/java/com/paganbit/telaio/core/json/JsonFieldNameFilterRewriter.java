package com.paganbit.telaio.core.json;

import com.paganbit.telaio.core.exception.DalInvalidFilterException;
import com.turkraft.springfilter.parser.node.*;

import java.util.List;
import java.util.Objects;

/**
 * Rewrites a Turkraft {@link FilterNode} tree, replacing every field reference expressed with its JSON
 * wire name by the Java property name.
 *
 * <p>Only {@link FieldNode} names are translated, wherever they appear; literals, placeholders, operators,
 * and functions are kept, and the tree shape is unchanged. Both the JSON name and the Java name of a property are
 * accepted. A field the entity does not have is rejected with a {@link DalInvalidFilterException}.</p>
 *
 * @author Marco Pagan
 * @since 1.0.0
 */
public class JsonFieldNameFilterRewriter {

    private final JsonPropertyPathResolver pathResolver;

    /**
     * Creates the rewriter.
     *
     * @param pathResolver the resolver that translates each field path
     */
    public JsonFieldNameFilterRewriter(JsonPropertyPathResolver pathResolver) {
        this.pathResolver = pathResolver;
    }

    /**
     * Returns a copy of {@code node} with every {@link FieldNode} name translated from its JSON wire
     * name to the corresponding Java property name on {@code entityType}.
     *
     * @param node       the parsed filter tree
     * @param entityType the root entity type the field names are resolved against
     * @return a structurally identical tree with field names rewritten to Java property names
     * @throws DalInvalidFilterException if a field path references a property the entity does not have
     */
    public FilterNode rewrite(FilterNode node, Class<?> entityType) {
        return switch (node) {
            case FieldNode field -> rewriteField(field, entityType);
            case InfixOperationNode infix -> new InfixOperationNode(
                rewrite(infix.getLeft(), entityType), infix.getOperator(), rewrite(infix.getRight(), entityType));
            case PrefixOperationNode prefix -> new PrefixOperationNode(
                prefix.getOperator(), rewrite(prefix.getRight(), entityType));
            case PostfixOperationNode postfix -> new PostfixOperationNode(
                rewrite(postfix.getLeft(), entityType), postfix.getOperator());
            case FunctionNode function -> new FunctionNode(
                function.getFunction(), rewriteAll(function.getArguments(), entityType));
            case CollectionNode collection -> new CollectionNode(rewriteAll(collection.getItems(), entityType));
            case CollectionLikeNode like -> new CollectionLikeNode(
                rewrite(like.getLeft(), entityType), like.getOperator(), rewriteAll(like.getPatterns(), entityType));
            case PriorityNode priority -> new PriorityNode(rewrite(priority.getNode(), entityType));
            // InputNode, PlaceholderNode and any other leaf carry no field reference.
            default -> node;
        };
    }

    private FieldNode rewriteField(FieldNode field, Class<?> entityType) {
        JsonPropertyPathResolver.JavaPathResolution resolution =
            pathResolver.resolveJavaPath(entityType, field.getName());
        if (!resolution.resolved()) {
            throw DalInvalidFilterException.unknownField(
                Objects.requireNonNull(resolution.unresolvedSegment()), field.getName());
        }
        String javaName = resolution.javaPath();
        return javaName.equals(field.getName()) ? field : new FieldNode(javaName);
    }

    private List<FilterNode> rewriteAll(List<FilterNode> nodes, Class<?> entityType) {
        return nodes.stream().map(child -> rewrite(child, entityType)).toList();
    }
}

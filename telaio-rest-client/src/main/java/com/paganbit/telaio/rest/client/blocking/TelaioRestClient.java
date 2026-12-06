package com.paganbit.telaio.rest.client.blocking;

import com.paganbit.telaio.rest.client.blocking.v1.DalClient;
import com.paganbit.telaio.rest.client.internal.DalErrorMapper;
import com.paganbit.telaio.rest.client.internal.DalFilterStringConverters;
import com.paganbit.telaio.rest.client.internal.DalPayloadCodec;
import com.paganbit.telaio.rest.client.internal.DalUriFactory;
import com.paganbit.telaio.rest.contract.DalIdCodec;
import com.turkraft.springfilter.converter.FilterStringConverter;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.Objects;

/**
 * {@link TelaioClient} over a {@link RestClient} built with the base URL of the remote application.
 *
 * <p>The {@link RestClient} is used as given and never altered; a missing base URL fails its requests.
 * Instances are thread-safe.</p>
 *
 * @author Marco Pagan
 * @since 1.1.0
 */
public final class TelaioRestClient implements TelaioClient {

    private final DalRestClient.Wiring wiring;

    private TelaioRestClient(
        RestClient restClient,
        ObjectMapper objectMapper,
        FilterStringConverter filterStringConverter
    ) {
        DalPayloadCodec payloadCodec = new DalPayloadCodec(objectMapper);
        this.wiring = new DalRestClient.Wiring(
            restClient,
            new DalUriFactory(),
            payloadCodec,
            new DalErrorMapper(payloadCodec.mapper()),
            new DalIdCodec(payloadCodec.mapper()),
            filterStringConverter
        );
    }

    /**
     * Creates a client with a default mapper and the fallback filter converter.
     *
     * @param restClient the transport, built with the base URL of the remote application
     * @return the client
     */
    public static TelaioRestClient create(RestClient restClient) {
        return create(restClient, JsonMapper.builder().build());
    }

    /**
     * Creates a client with the given mapper and the fallback filter converter.
     *
     * @param restClient   the transport, built with the base URL of the remote application
     * @param objectMapper the mapper the wire mapper is derived from
     * @return the client
     */
    public static TelaioRestClient create(RestClient restClient, ObjectMapper objectMapper) {
        return create(restClient, objectMapper, DalFilterStringConverters.pinned());
    }

    /**
     * Creates a client with a default mapper and the given filter converter.
     *
     * @param restClient            the transport, built with the base URL of the remote application
     * @param filterStringConverter the renderer of the filter trees
     * @return the client
     */
    public static TelaioRestClient create(RestClient restClient, FilterStringConverter filterStringConverter) {
        return create(restClient, JsonMapper.builder().build(), filterStringConverter);
    }

    /**
     * Creates a client.
     *
     * <p>The wire mapper is derived from the given one, with the wire contract pinned on top: lenient
     * deserialization, and the {@code null} values of {@link java.util.Map} payloads written regardless of
     * the inclusion configuration. The filter converter renders the filter trees of
     * {@code DalClient.read(FilterNode, ...)}.</p>
     *
     * @param restClient            the transport, built with the base URL of the remote application
     * @param objectMapper          the mapper the wire mapper is derived from
     * @param filterStringConverter the renderer of the filter trees
     * @return the client
     */
    public static TelaioRestClient create(
        RestClient restClient, ObjectMapper objectMapper, FilterStringConverter filterStringConverter) {
        Objects.requireNonNull(restClient, "restClient must not be null");
        Objects.requireNonNull(objectMapper, "objectMapper must not be null");
        Objects.requireNonNull(filterStringConverter, "filterStringConverter must not be null");
        return new TelaioRestClient(restClient, objectMapper, filterStringConverter);
    }

    @Override
    public <E, I> DalClient<E, I> dal(String dalName, Class<E> entityType, Class<I> idType) {
        Objects.requireNonNull(dalName, "dalName must not be null");
        Objects.requireNonNull(entityType, "entityType must not be null");
        Objects.requireNonNull(idType, "idType must not be null");
        if (dalName.isBlank()) {
            throw new IllegalArgumentException("dalName must not be blank");
        }
        return new DalRestClient<>(wiring, dalName, entityType, idType);
    }
}

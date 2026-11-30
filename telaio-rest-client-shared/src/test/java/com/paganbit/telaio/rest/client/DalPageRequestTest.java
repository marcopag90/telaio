package com.paganbit.telaio.rest.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link DalPageRequest}: the factories, the copy of the sort, and the validation of page
 * and size.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DalPageRequestTest {

    @Test
    void unpaged_hasNoPagingNorSorting() {
        DalPageRequest request = DalPageRequest.unpaged();

        assertThat(request.page()).isNull();
        assertThat(request.size()).isNull();
        assertThat(request.sort()).isEmpty();
    }

    @Test
    void of_setsPageAndSizeWithoutSorting() {
        DalPageRequest request = DalPageRequest.of(2, 50);

        assertThat(request.page()).isEqualTo(2);
        assertThat(request.size()).isEqualTo(50);
        assertThat(request.sort()).isEmpty();
    }

    @Test
    void withSort_keepsThePagingAndSetsTheOrders() {
        DalPageRequest request = DalPageRequest.of(1, 10)
            .withSort(DalSort.asc("name"), DalSort.desc("price"));

        assertThat(request.page()).isEqualTo(1);
        assertThat(request.size()).isEqualTo(10);
        assertThat(request.sort()).containsExactly(DalSort.asc("name"), DalSort.desc("price"));
    }

    @Test
    void constructor_copiesTheSort() {
        List<DalSort> mutable = new ArrayList<>(List.of(DalSort.asc("name")));
        DalPageRequest request = new DalPageRequest(0, 20, mutable);

        mutable.add(DalSort.desc("price"));

        assertThat(request.sort()).containsExactly(DalSort.asc("name"));
    }

    @Test
    void constructor_withNullPageAndSize_accepts() {
        DalPageRequest request = new DalPageRequest(null, null, List.of());

        assertThat(request.page()).isNull();
        assertThat(request.size()).isNull();
    }

    @Test
    void constructor_withNegativePage_throwsIllegalArgumentException() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new DalPageRequest(-1, 20, List.of()))
            .withMessageContaining("page");
    }

    @Test
    void constructor_withSizeBelowOne_throwsIllegalArgumentException() {
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new DalPageRequest(0, 0, List.of()))
            .withMessageContaining("size");
    }
}

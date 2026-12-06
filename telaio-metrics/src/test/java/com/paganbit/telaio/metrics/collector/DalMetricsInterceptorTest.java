package com.paganbit.telaio.metrics.collector;

import com.paganbit.telaio.core.Dal;
import com.paganbit.telaio.core.adapter.DalOperationType;
import com.paganbit.telaio.core.exception.DalEntityNotFoundException;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link DalMetricsInterceptor}: the outcome of each invocation, the operations passed
 * through, and the resilience to a failing recorder.
 */
@ExtendWith(MockitoExtension.class)
class DalMetricsInterceptorTest {

    @Mock
    private DalMetricsRecorder aggregator;
    @Mock
    private MethodInvocation invocation;

    private DalMetricsInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new DalMetricsInterceptor(
            "testDal", EnumSet.allOf(DalOperationType.class), List.of(aggregator));
    }

    @Test
    void successfulOperation_recordsSuccess() throws Throwable {
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("create", Map.class));
        when(invocation.proceed()).thenReturn("entity");

        Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo("entity");
        verify(aggregator)
            .doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), eq(DalMetricsOutcome.SUCCESS));
    }

    @Test
    void failingOperation_recordsErrorAndRethrows() throws Throwable {
        RuntimeException failure = new RuntimeException("boom");
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("delete", Object.class));
        when(invocation.proceed()).thenThrow(failure);

        assertThatThrownBy(() -> interceptor.invoke(invocation)).isSameAs(failure);

        verify(aggregator).doRecord(eq("testDal"), eq(DalOperationType.DELETE), anyLong(), eq(DalMetricsOutcome.ERROR));
    }

    @Test
    void clientFault_recordsClientErrorAndRethrows() throws Throwable {
        // A missing/hidden entity is the caller's fault: counted apart from service errors.
        DalEntityNotFoundException failure = new DalEntityNotFoundException(Object.class, 42L);
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("delete", Object.class));
        when(invocation.proceed()).thenThrow(failure);

        assertThatThrownBy(() -> interceptor.invoke(invocation)).isSameAs(failure);

        verify(aggregator).doRecord(
            eq("testDal"), eq(DalOperationType.DELETE), anyLong(), eq(DalMetricsOutcome.CLIENT_ERROR));
    }

    @Test
    void operationOutsideMeasuredSet_passesThroughWithoutRecording() throws Throwable {
        interceptor = new DalMetricsInterceptor("testDal", EnumSet.of(DalOperationType.CREATE), List.of(aggregator));
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("delete", Object.class));
        when(invocation.proceed()).thenReturn(null);

        interceptor.invoke(invocation);

        verify(invocation).proceed();
        verifyNoInteractions(aggregator);
    }

    @Test
    void methodWithoutDalOperation_passesThroughWithoutRecording() throws Throwable {
        when(invocation.getMethod()).thenReturn(Object.class.getMethod("toString"));
        when(invocation.proceed()).thenReturn("stub");

        Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo("stub");
        verifyNoInteractions(aggregator);
    }

    @Test
    void recorderFailure_doesNotBreakTheBusinessResult() throws Throwable {
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("create", Map.class));
        when(invocation.proceed()).thenReturn("entity");
        doThrow(new IllegalStateException("aggregator down"))
            .when(aggregator)
            .doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), any(DalMetricsOutcome.class));

        Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo("entity");
    }

    @Test
    void recorderFailure_doesNotMaskTheBusinessException() throws Throwable {
        RuntimeException failure = new RuntimeException("boom");
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("create", Map.class));
        when(invocation.proceed()).thenThrow(failure);
        doThrow(new IllegalStateException("aggregator down"))
            .when(aggregator)
            .doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), any(DalMetricsOutcome.class));

        assertThatThrownBy(() -> interceptor.invoke(invocation)).isSameAs(failure);
    }

    @Test
    void multipleRecorders_allReceiveTheMeasurement_andOneFailureDoesNotStopTheOthers() throws Throwable {
        DalMetricsRecorder first = mock(DalMetricsRecorder.class);
        DalMetricsRecorder second = mock(DalMetricsRecorder.class);
        doThrow(new IllegalStateException("first down"))
            .when(first).doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), any(DalMetricsOutcome.class));
        interceptor = new DalMetricsInterceptor(
            "testDal", EnumSet.allOf(DalOperationType.class), List.of(first, second));
        when(invocation.getMethod()).thenReturn(Dal.class.getMethod("create", Map.class));
        when(invocation.proceed()).thenReturn("entity");

        Object result = interceptor.invoke(invocation);

        assertThat(result).isEqualTo("entity");
        verify(first).doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), eq(DalMetricsOutcome.SUCCESS));
        verify(second).doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), eq(DalMetricsOutcome.SUCCESS));
    }

    @Test
    void readOperation_isMeasured() throws Throwable {
        when(invocation.getMethod()).thenReturn(
            Dal.class.getMethod("read", com.turkraft.springfilter.parser.node.FilterNode.class,
                org.springframework.data.domain.Pageable.class));
        when(invocation.proceed()).thenReturn(null);

        interceptor.invoke(invocation);

        verify(aggregator).doRecord(eq("testDal"), eq(DalOperationType.READ), anyLong(), eq(DalMetricsOutcome.SUCCESS));
        verify(aggregator, never())
            .doRecord(eq("testDal"), eq(DalOperationType.CREATE), anyLong(), any(DalMetricsOutcome.class));
    }
}

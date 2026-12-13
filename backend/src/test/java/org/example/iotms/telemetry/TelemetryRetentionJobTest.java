package org.example.iotms.telemetry;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelemetryRetentionJobTest {

    @Mock TelemetryEventRepository repository;

    @Test
    void purge_drainsFullBatchesUntilSmallerBatchReturned() {
        when(repository.deleteOldHeartbeats(any(), eq(100))).thenReturn(100, 100, 25);
        when(repository.deleteOldEvents(any(), eq(100))).thenReturn(100, 0);

        var job = new TelemetryRetentionJob(repository, 3, 30, 100);
        long total = job.purge();

        assertThat(total).isEqualTo(325);
        verify(repository, times(3)).deleteOldHeartbeats(any(), eq(100));
        verify(repository, times(2)).deleteOldEvents(any(), eq(100));
    }

    @Test
    void purge_whenNothingToDelete_returnsZero() {
        when(repository.deleteOldHeartbeats(any(), eq(50))).thenReturn(0);
        when(repository.deleteOldEvents(any(), eq(50))).thenReturn(0);

        var job = new TelemetryRetentionJob(repository, 3, 30, 50);

        assertThat(job.purge()).isZero();
    }
}


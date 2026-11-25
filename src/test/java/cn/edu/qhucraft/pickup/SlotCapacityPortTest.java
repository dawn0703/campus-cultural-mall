package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.pickup.persistence.JdbcSlotCapacityPort;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SlotCapacityPortTest {
    @Test
    void locksPointsInIdOrderAndRejectsMissingPoint() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.queryForList(anyString(), eq(Long.class), anyLong())).thenReturn(List.of(1L), List.of());
        var port = new JdbcSlotCapacityPort(jdbc);
        assertThrows(DomainException.class, () -> port.lockPoints(List.of(9L, 2L, 9L)));
        var order = inOrder(jdbc);
        order.verify(jdbc).queryForList(anyString(), eq(Long.class), eq(2L));
        order.verify(jdbc).queryForList(anyString(), eq(Long.class), eq(9L));
    }

    @Test
    void rejectsFailedCapacityUpdates() {
        JdbcTemplate jdbc = mock(JdbcTemplate.class);
        when(jdbc.update(anyString(), anyLong())).thenReturn(0);
        var port = new JdbcSlotCapacityPort(jdbc);
        assertThrows(DomainException.class, () -> port.reserve(1));
        assertThrows(DomainException.class, () -> port.release(1));
    }
}

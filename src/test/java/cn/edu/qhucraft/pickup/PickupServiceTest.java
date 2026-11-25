package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.common.DomainException;
import cn.edu.qhucraft.pickup.application.PickupDtos.SlotWrite;
import cn.edu.qhucraft.pickup.persistence.JdbcPickupService;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.OffsetDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PickupServiceTest {
    @Test void rejectsOverlappingSlotAfterLockingPoint() {
        var db=mock(JdbcTemplate.class);
        when(db.queryForList(anyString(),eq(Long.class),anyLong())).thenReturn(List.of(1L));
        when(db.queryForObject(anyString(),eq(Integer.class),anyLong(),any(),any())).thenReturn(1);
        var start=OffsetDateTime.parse("2027-01-01T10:00:00+08:00");
        var ex=assertThrows(DomainException.class,()->new JdbcPickupService(db).createSlot(1,new SlotWrite(start,start.plusHours(1),5)));
        assertEquals("SLOT_OVERLAP",ex.getCode());
        verify(db,never()).update(any(org.springframework.jdbc.core.PreparedStatementCreator.class),any(org.springframework.jdbc.support.KeyHolder.class));
    }
    @Test void rejectsInvalidPointWithoutWriting() {
        var db=mock(JdbcTemplate.class);
        var ex=assertThrows(DomainException.class,()->new JdbcPickupService(db).createPoint(new cn.edu.qhucraft.pickup.application.PickupDtos.PointWrite(" ","地址",null)));
        assertEquals("INVALID_ARGUMENT",ex.getCode());
        verifyNoInteractions(db);
    }
}

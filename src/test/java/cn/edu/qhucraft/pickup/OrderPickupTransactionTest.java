package cn.edu.qhucraft.pickup;

import cn.edu.qhucraft.order.application.OrderPickupPort;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.IllegalTransactionStateException;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("mysql")
@EnabledIfEnvironmentVariable(named="RUN_MYSQL_TESTS",matches="true")
class OrderPickupTransactionTest {
    @Autowired OrderPickupPort pickup;
    @Autowired JdbcTemplate db;

    @Test void lookupWorksBeforeTransactionButWritesRequireOne() {
        PickupMySqlTest.prepareDatabase(db);
        assertNull(pickup.findOrderIdByPickupCode("NOTREAL00000"));
        assertThrows(IllegalTransactionStateException.class,()->pickup.cancelReservation(-1));
    }
}

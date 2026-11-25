package cn.edu.qhucraft.config;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Only explicitly annotated persistence interfaces are registered in database mode. */
@Configuration
@Profile("mysql")
@MapperScan(basePackages = "cn.edu.qhucraft", annotationClass = Mapper.class)
public class MySqlPersistenceConfiguration {
}

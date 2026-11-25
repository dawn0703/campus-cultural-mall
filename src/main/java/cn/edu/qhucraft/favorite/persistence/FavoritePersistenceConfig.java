package cn.edu.qhucraft.favorite.persistence;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * favorite 模块持久化装配。仅在 mysql profile 下扫描本包 Mapper；
 * scaffold 模式不连库，不实例化 Mapper，避免无数据源启动失败。
 */
@Configuration
@Profile("mysql")
@MapperScan("cn.edu.qhucraft.favorite.persistence")
public class FavoritePersistenceConfig {
}

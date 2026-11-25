package cn.edu.qhucraft.catalog.persistence;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * catalog 模块持久化装配。仅在 mysql profile 下扫描本包 Mapper；
 * scaffold 模式不连库，不实例化 Mapper，避免无数据源启动失败。
 * 跨模块不扫描他人 Mapper，持久化边界按 design/03 约定保持独立。
 */
@Configuration
@Profile("mysql")
@MapperScan("cn.edu.qhucraft.catalog.persistence")
public class CatalogPersistenceConfig {
}

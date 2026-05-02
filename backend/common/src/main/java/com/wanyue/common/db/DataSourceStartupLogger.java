package com.wanyue.common.db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DataSourceStartupLogger implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSourceStartupLogger.class);
    private final DataSource dataSource;

    public DataSourceStartupLogger(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            log.info("M01 datasource connected: url={}, user={}", connection.getMetaData().getURL(), connection.getMetaData().getUserName());
        }
    }
}

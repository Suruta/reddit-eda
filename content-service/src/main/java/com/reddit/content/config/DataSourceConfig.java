package com.reddit.content.config;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

import com.zaxxer.hikari.HikariDataSource;

@Configuration(proxyBeanMethods = false)
public class DataSourceConfig {
	@Bean(defaultCandidate = false)
	@Qualifier("writer")
	@ConfigurationProperties("app.datasource.writer")
	HikariDataSource writerDataSource() {
		return DataSourceBuilder.create().type(HikariDataSource.class).build();
	}

	@Bean(defaultCandidate = false)
	@Qualifier("reader")
	@ConfigurationProperties("app.datasource.reader")
	HikariDataSource readerDataSource() {
		return DataSourceBuilder.create().type(HikariDataSource.class).build();
	}

	@Bean
	@Primary
	DataSource dataSource(@Qualifier("writer") DataSource writer,
												@Qualifier("reader") DataSource reader) {
		var proxy = new LazyConnectionDataSourceProxy(writer);
		proxy.setReadOnlyDataSource(reader);
		return proxy;
	}
}
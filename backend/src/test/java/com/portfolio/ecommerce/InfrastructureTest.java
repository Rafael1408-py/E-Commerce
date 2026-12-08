package com.portfolio.ecommerce;

import com.portfolio.ecommerce.messaging.RabbitTopologyConfig;
import com.portfolio.ecommerce.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Prova que a aplicação sobe e conversa de verdade com PostgreSQL, Redis e RabbitMQ. */
class InfrastructureTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Test
    void flywayAppliesMigrationsAndCreatesExtension() {
        Boolean v1Success = jdbcTemplate.queryForObject(
                "select success from flyway_schema_history where version = '1'", Boolean.class);
        Integer trigramExtensions = jdbcTemplate.queryForObject(
                "select count(*) from pg_extension where extname = 'pg_trgm'", Integer.class);

        assertThat(v1Success).isTrue();
        assertThat(trigramExtensions).isEqualTo(1);
    }

    @Test
    void healthEndpointReportsAllInfrastructureUp() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"))
                .andExpect(jsonPath("$.components.redis.status").value("UP"))
                .andExpect(jsonPath("$.components.rabbit.status").value("UP"));
    }

    @Test
    void cacheManagerIsBackedByRedis() {
        assertThat(cacheManager).isInstanceOf(RedisCacheManager.class);
    }

    @Test
    void rabbitExchangesAreDeclaredOnTheBroker() {
        assertThatCode(() -> {
            rabbitTemplate.execute(channel ->
                    channel.exchangeDeclarePassive(RabbitTopologyConfig.EVENTS_EXCHANGE));
            rabbitTemplate.execute(channel ->
                    channel.exchangeDeclarePassive(RabbitTopologyConfig.DEAD_LETTER_EXCHANGE));
        }).doesNotThrowAnyException();
    }
}

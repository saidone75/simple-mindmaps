/*
 * Alice's Simple Mind Maps
 * Copyright (C) 2026 Miss Alice & Saidone
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.saidone.mindmaps.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.val;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

@Configuration
public class ApplicationConfig {
    @Value("${wikimedia.user-agent:AliceSimpleMindMap/1.0 (+https://github.com/saidone/simple-mindmap; mailto:bot-traffic@wikimedia.org)}")
    private String wikimediaUserAgent;

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    @Bean(name = "openAiRestClient")
    public RestClient openAiRestClient() {
        return RestClient.builder()
                .requestFactory(requestFactory(30, 180))
                .baseUrl("https://api.openai.com/v1")
                .build();
    }

    @Bean(name = "wikimediaRestClient")
    public RestClient wikimediaRestClient() {
        return RestClient.builder()
                .requestFactory(requestFactory(15, 30))
                .baseUrl("https://commons.wikimedia.org/w/api.php")
                .defaultHeader("User-Agent", wikimediaUserAgent)
                .defaultHeader("Accept", "application/json")
                .build();
    }

    private static SimpleClientHttpRequestFactory requestFactory(int connectSeconds, int readSeconds) {
        val factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(connectSeconds));
        factory.setReadTimeout(Duration.ofSeconds(readSeconds));
        return factory;
    }
}

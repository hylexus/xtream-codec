/*
 * Copyright 2024-present the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.configuration;

import io.github.hylexus.xtream.codec.core.BeanMetadataRegistry;
import io.github.hylexus.xtream.codec.core.EntityCodec;
import io.github.hylexus.xtream.codec.ext.jt808.boot.condition.ConditionalOnJt808Server;
import io.github.hylexus.xtream.codec.ext.jt808.boot.properties.XtreamJt808ServerProperties;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808BytesProcessor;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808RequestDecoder;
import io.github.hylexus.xtream.codec.ext.jt808.codec.Jt808ResponseEncoder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.actuate.mapping.DispatcherHandlerXtreamMappingDescriptionProvider;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.actuate.mapping.XtreamMappingDescriptionProvider;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.actuate.request.Jt808DashboardErrorStore;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.boot.properties.XtreamJt808ServerDashboardProperties;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller.*;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.Jt808ServerSimpleMetricsHolder;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.domain.values.SimpleTypes;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.handler.Jt808DashboardRequestLifecycleListener;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.handler.Jt808SessionInfoCollector;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.handler.RequestInfoCollector;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.Jt808DashboardCodecService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.Jt808DashboardMappingService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.Jt808DashboardMetricsService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.Jt808DashboardMetricsServiceWithMicroMeter;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.DefaultJt808DashboardMappingService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.DefaultJt808DashboardMetricsService;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardCodecServiceImpl;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapSampler;
import io.github.hylexus.xtream.codec.ext.jt808.extensions.Jt808CommandSender;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808AttachmentSessionManager;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808MessageDescriptionRegistry;
import io.github.hylexus.xtream.codec.ext.jt808.spec.Jt808SessionManager;
import io.github.hylexus.xtream.codec.server.reactive.spec.event.XtreamEventPublisher;
import io.github.hylexus.xtream.codec.server.reactive.spec.handler.XtreamHandlerMapping;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.time.Clock;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * @author hylexus
 */
@Import({
        BuiltinJt808DashboardConfigurationWithMicroMeter.class,
        BuiltinJt808DashboardConfiguration.HeatmapConfiguration.class
})
public class BuiltinJt808DashboardConfiguration {

    @ConditionalOnProperty(prefix = "jt808-server.features.dashboard.metrics-heatmap", name = "enabled", havingValue = "true")
    static class HeatmapConfiguration {
        @Bean(initMethod = "start", destroyMethod = "close")
        Jt808DashboardHeatmapSampler jt808DashboardHeatmapSampler(
                Jt808ServerSimpleMetricsHolder metricsHolder,
                ObjectProvider<Jt808SessionManager> instructionSessions,
                ObjectProvider<Jt808AttachmentSessionManager> attachmentSessions) {
            return new Jt808DashboardHeatmapSampler(metricsHolder, instructionSessions.getIfAvailable(),
                    attachmentSessions.getIfAvailable(), Clock.systemUTC());
        }

        @Bean
        BuiltinJt808DashboardHeatmapController builtinJt808DashboardHeatmapController(Jt808DashboardHeatmapSampler sampler) {
            return new BuiltinJt808DashboardHeatmapController(sampler);
        }
    }

    @Bean
    Jt808ServerSimpleMetricsHolder metricsHolder() {
        return new Jt808ServerSimpleMetricsHolder(
                new SimpleTypes.SessionInfo(),
                new SimpleTypes.SessionInfo(),
                new SimpleTypes.SessionInfo(),
                new SimpleTypes.SessionInfo(),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>()),
                new SimpleTypes.RequestInfo(new LongAdder(), new ConcurrentHashMap<>())
        );
    }

    @Bean
    @ConditionalOnBean(Jt808SessionManager.class)
    Jt808SessionInfoCollector sessionInfoCollector(
            Jt808ServerSimpleMetricsHolder serverSimpleMetricsHolder,
            XtreamEventPublisher eventPublisher,
            @Autowired(required = false) Jt808SessionManager sessionManager,
            @Autowired(required = false) Jt808AttachmentSessionManager attachmentSessionManager) {
        return new Jt808SessionInfoCollector(serverSimpleMetricsHolder, sessionManager, attachmentSessionManager, eventPublisher);
    }

    @Bean
    RequestInfoCollector requestInfoCollector(Jt808ServerSimpleMetricsHolder metricsHolder, Jt808MessageDescriptionRegistry descriptor) {
        return new RequestInfoCollector(metricsHolder, descriptor);
    }

    @Bean
    @ConditionalOnMissingBean
    Jt808DashboardMetricsService jt808DashboardMetricsService(
            XtreamJt808ServerProperties serverProperties,
            XtreamEventPublisher eventPublisher,
            Jt808ServerSimpleMetricsHolder metricsHolder,
            Jt808DashboardErrorStore errorStore) {
        return new DefaultJt808DashboardMetricsService(serverProperties, eventPublisher, metricsHolder, errorStore);
    }

    @Bean
    BuiltinJt808DashboardMetricsController builtinJt808DashboardMetricsController(
            @Nullable @Autowired(required = false) Jt808DashboardMetricsServiceWithMicroMeter metricsServiceWithMicroMeter,
            Jt808DashboardMetricsService metricsService) {
        return new BuiltinJt808DashboardMetricsController(metricsService, metricsServiceWithMicroMeter);
    }

    @Bean
    XtreamMappingDescriptionProvider dispatcherHandlerXtreamMappingDescriptionProvider(
            Jt808MessageDescriptionRegistry descriptionRegistry,
            List<XtreamHandlerMapping> handlerMappingList) {
        return new DispatcherHandlerXtreamMappingDescriptionProvider(handlerMappingList, descriptionRegistry);
    }

    @Bean
    Jt808DashboardMappingService jt808DashboardMappingService(ObjectProvider<XtreamMappingDescriptionProvider> mappingDescriptionProviders) {
        return new DefaultJt808DashboardMappingService(mappingDescriptionProviders.orderedStream().toList());
    }

    @Bean
    BuiltinJt808DashboardCommonController builtinJt808DashboardCommonController(
            XtreamJt808ServerProperties serverProperties,
            XtreamJt808ServerDashboardProperties dashboardProperties,
            Jt808DashboardMappingService dashboardMappingService,
            ObjectProvider<Jt808DashboardHeatmapSampler> heatmapSampler) {
        return new BuiltinJt808DashboardCommonController(
                serverProperties, dashboardProperties, dashboardMappingService,
                heatmapSampler.getIfAvailable() != null
        );
    }

    @Bean
    Jt808DashboardRequestLifecycleListener jt808DashboardRequestLifecycleListener(XtreamEventPublisher eventPublisher, Jt808MessageDescriptionRegistry descriptionRegistry) {
        return new Jt808DashboardRequestLifecycleListener(eventPublisher, descriptionRegistry);
    }

    @Bean
    BuiltinJt808DashboardSessionController builtinJt808DashboardSessionController(
            @Autowired(required = false) Jt808SessionManager sessionManager,
            @Autowired(required = false) Jt808AttachmentSessionManager attachmentSessionManager) {
        return new BuiltinJt808DashboardSessionController(sessionManager, attachmentSessionManager);
    }

    @Bean
    BuiltinJt808DashboardPublisherController builtinJt808DashboardPublisherController(XtreamEventPublisher eventPublisher) {
        return new BuiltinJt808DashboardPublisherController(eventPublisher);
    }

    @Bean
    Jt808DashboardCodecService jt808DashboardCodecService(
            XtreamJt808ServerDashboardProperties dashboardProperties,
            EntityCodec entityCodec,
            Jt808RequestDecoder requestDecoder,
            Jt808ResponseEncoder responseEncoder,
            Jt808BytesProcessor bytesProcessor) {
        return new Jt808DashboardCodecServiceImpl(dashboardProperties, entityCodec, requestDecoder, responseEncoder, bytesProcessor);
    }

    @Bean
    BuiltinJt808DashboardCodecController builtinJt808DashboardCodecController(Jt808DashboardCodecService service, BeanMetadataRegistry beanMetadataRegistry) {
        return new BuiltinJt808DashboardCodecController(service, beanMetadataRegistry);
    }

    @Bean
    @ConditionalOnJt808Server(serverType = ConditionalOnJt808Server.ServerType.INSTRUCTION_SERVER, protocolType = ConditionalOnJt808Server.ProtocolType.ANY)
    BuiltinJt808DashboardCommandController builtinJt808DashboardCommandController(Jt808CommandSender commandSender) {
        return new BuiltinJt808DashboardCommandController(commandSender);
    }

}

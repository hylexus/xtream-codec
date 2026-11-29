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

package io.github.hylexus.xtream.codec.ext.jt808.dashboard.controller;

import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapHistory;
import io.github.hylexus.xtream.codec.ext.jt808.dashboard.service.impl.Jt808DashboardHeatmapSampler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BuiltinJt808DashboardHeatmapController {
    private final Jt808DashboardHeatmapSampler sampler;

    public BuiltinJt808DashboardHeatmapController(Jt808DashboardHeatmapSampler sampler) {
        this.sampler = sampler;
    }

    @GetMapping("/dashboard-api/jt808/v1/metrics/heatmap")
    public Jt808DashboardHeatmapHistory.Snapshot heatmap() {
        return this.sampler.snapshot();
    }
}

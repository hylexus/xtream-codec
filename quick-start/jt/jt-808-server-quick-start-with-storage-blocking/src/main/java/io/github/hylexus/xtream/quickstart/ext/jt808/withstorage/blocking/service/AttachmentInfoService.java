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

package io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.service;

import io.github.hylexus.xtream.codec.base.web.domain.dto.PageableDto;
import io.github.hylexus.xtream.codec.base.web.domain.vo.PageableVo;
import io.github.hylexus.xtream.codec.ext.jt808.builtin.messages.ext.BuiltinMessage1210;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.converter.Jt808EntityConverter;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.entity.Jt808AlarmAttachmentInfoEntity;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.domain.vo.Jt808AlarmAttachmentInfoVo;
import io.github.hylexus.xtream.quickstart.ext.jt808.withstorage.blocking.mapper.Jt808AlarmAttachmentInfoMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AttachmentInfoService {
    private final Jt808AlarmAttachmentInfoMapper mapper;

    public AttachmentInfoService(Jt808AlarmAttachmentInfoMapper mapper) {
        this.mapper = mapper;
    }

    public void saveAlarmInfo(String terminalId, String filePath, BuiltinMessage1210.AttachmentItem attachmentItem) {
        final Jt808AlarmAttachmentInfoEntity entity = Jt808EntityConverter.toAlarmInfoEntity(terminalId, filePath, attachmentItem);
        this.mapper.insert(entity);
    }

    public PageableVo<Jt808AlarmAttachmentInfoVo> listAlarmAttachmentInfo(PageableDto dto) {
        final long total = this.mapper.count(dto);
        if (total <= 0) {
            return PageableVo.empty();
        }

        final List<Jt808AlarmAttachmentInfoVo> records = this.mapper.list(dto).stream().map(entity -> {
            final Jt808AlarmAttachmentInfoVo vo = Jt808EntityConverter.armInfoEntityToVo(entity);
            vo.setPreviewUrl("/api/jt-808-quick-start-with-storage/v1/data-query/attachment-info/" + entity.getId() + "/preview");
            return vo;
        }).toList();

        return PageableVo.of(total, records);
    }

}

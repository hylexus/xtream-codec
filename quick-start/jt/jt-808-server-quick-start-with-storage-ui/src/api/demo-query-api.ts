import {request} from "../utils/request.ts";
import {AlarmInfoVo, QuickstartServerConfig, TraceLogVo} from "../types/model.ts";

export const requestServerConfig = async (): Promise<QuickstartServerConfig> => {
    return await request({path: 'api/jt-808-quick-start-with-storage/v1/data-query/server-config', method: 'GET'});
}

export const requestAlarmInfo = async (query: {pageNumber: number, pageSize: number}): Promise<{ data: AlarmInfoVo[], total: number }> => {
    return await request({
        path: 'api/jt-808-quick-start-with-storage/v1/data-query/attachment-info',
        method: 'GET',
        params: query
    });
}

export const requestTraceLog = async (query: {pageNumber: number, pageSize: number}): Promise<{ data: TraceLogVo[], total: number }> => {
    return await request({
        path: 'api/jt-808-quick-start-with-storage/v1/data-query/trace-log',
        method: 'GET',
        params: query
    });
}

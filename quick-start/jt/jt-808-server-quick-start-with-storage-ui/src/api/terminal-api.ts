import {Command8104Response, TerminalVo} from "../types/model.ts";
import {request} from "../utils/request.ts";

export const requestTerminalList = async (query: object): Promise<{ data: TerminalVo[], total: number }> => {
    return await request({
        path: 'dashboard-api/jt808/v1/session/instruction-sessions',
        method: 'GET',
        params: query
    });
}
export const requestSendCommand8104 = async (data: {sessionId: string, timeout: number}): Promise<Command8104Response> => {
    return await request({
        path: 'api/jt-808-quick-start-with-storage/v1/command/8104',
        method: 'POST',
        // 给服务端返回终端应答超时的提示留出时间
        timeout: (data.timeout + 5) * 1000,
        data
    });
}

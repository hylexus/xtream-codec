import { SVGProps } from "react";

export type IconSvgProps = SVGProps<SVGSVGElement> & {
  size?: number;
};

export interface Session {
  id: string;
  terminalId: string;
  remoteIp?: string | null;
  remotePort?: number | null;
  serverType: string;
  protocolVersion: string;
  protocolType: string;
  creationTime: string;
  lastCommunicateTime: string;
}

export type SessionType = "instruction" | "attachment";

export interface Event {
  type: number;
  messageId?: number;
  messageDesc?: string;
  hexString?: string;
  mergedHexString?: string;
  command?: string;
  eventTime?: string;
  remoteAddress?: string;
  reason?: string;
}

export enum EventType {
  ALL = -1, // 所有事件
  BEFORE_COMMAND_SEND = -103, // 指令下发
  BEFORE_RESPONSE_SEND, // 发送响应
  AFTER_SUB_REQUEST_MERGED, // 合并请求
  AFTER_REQUEST_RECEIVED, // 收到请求
  AFTER_SESSION_CREATED, // Session创建
  BEFORE_SESSION_CLOSED, // Session关闭
}

// interface SessionCount {
//   max: number;
//   current: number;
// }
// interface SessionRequest {
//   total: number;
//   details: any;
// }

export interface Metrics {
  [key: string]: any;
}

export interface JavaRuntime {
  name: String;
  version: String;
}

export interface JavaVendor {
  name: String;
  version: String;
}

export interface JvmInfo {
  name: String;
  vendor: String;
  version: String;
}

export interface JavaInfo {
  version: String;
  jvm: JvmInfo;
  runtime: JavaRuntime;
  vendor: JavaVendor;
}

export interface OsInfo {
  name: String;
  arch: string;
  version: string;
}

export interface DependencyInfo {
  name: string;
  version: string;
}

export interface Dependencies {
  spring: DependencyInfo;
  springBoot: DependencyInfo;
  xtreamCodec: DependencyInfo;
  netty?: {
    nettyBuffer?: DependencyInfo;
  };
}

export interface TcpServerProperties {
  enabled: boolean;
  port?: number;
}

export interface UdpServerProperties {
  enabled: boolean;
  port?: number;
}

export interface ServerInfo {
  dashboardFeatures?: {
    metricsHeatmapEnabled?: boolean;
    notice?: {
      status: "default" | "accent" | "success" | "warning" | "danger";
      title?: string;
      content?: string;
    };
  };
  dependencies: Dependencies;
  // 服务启动时间
  serverStartupTime: string;
  // 服务配置(application.yaml#jt808-server.*)
  jt808ServerConfig: {
    instructionServer?: {
      tcpServer?: TcpServerProperties;
      udpServer?: UdpServerProperties;
    };
    attachmentServer?: {
      tcpServer?: TcpServerProperties;
      udpServer?: UdpServerProperties;
    };
    eventPublisher?: {
      publisherType?: string;
    };
  };
  java: JavaInfo;
  os: OsInfo;
}

export interface Dic {
  [key: string]: any;
}

export type CodecTraceDirection = "ENCODE" | "DECODE" | "UNKNOWN";

export type CodecTraceNodeKind =
  | "ROOT"
  | "FIELD"
  | "NESTED_FIELD"
  | "COLLECTION"
  | "COLLECTION_ITEM"
  | "MAP"
  | "MAP_ENTRY"
  | "MAP_ENTRY_ITEM"
  | "LENGTH_FIELD"
  | "VIRTUAL_ENTITY"
  | "VIRTUAL_FIELD"
  | "UNKNOWN";

export type CodecTraceStatus = "STARTED" | "SUCCESS" | "ERROR" | "SKIPPED";

export interface CodecTraceDiagnostic {
  level: string;
  message: string;
  nodeId?: string;
  byteOffset?: number;
  code?: string;
}

export interface CodecTraceNode {
  id: string;
  parentId?: string | null;
  kind: CodecTraceNodeKind;
  name: string;
  path?: string | null;
  javaType?: string | null;
  processorType?: string | null;
  value?: unknown;
  valueSummary?: string | null;
  byteStart?: number | null;
  byteEnd?: number | null;
  hex?: string | null;
  status: CodecTraceStatus;
  attributes: Record<string, unknown>;
  diagnostics: CodecTraceDiagnostic[];
  children: CodecTraceNode[];
}

export interface CodecTraceView {
  direction: CodecTraceDirection;
  entityClass?: string | null;
  payloadHex?: string | null;
  root: CodecTraceNode;
  nodes: CodecTraceNode[];
  nodeIdsByByteOffset: Record<string, string[]>;
  diagnostics: CodecTraceDiagnostic[];
}

export interface CodecDebugEntityOption {
  targetClass: string;
  messageId: number;
  encryptionType: number;
  maxPackageSize: number;
  reversedBit15InHeader: number;
  desc: string;
}

export interface CodecDebugOptions {
  defaultTerminalId: string;
  classMetadata: CodecDebugEntityOption[];
}

export interface CodecDebugTracker {
  rawHexString: string;
  escapedHexString: string;
  details: CodecTraceView;
}

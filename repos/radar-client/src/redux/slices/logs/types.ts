export type Line = {
  value: string;
  match: boolean;
};

export type LogsState = {
  fetching: boolean;
  error: string;
  logs: string;
  lines: Line[][];

  more: boolean;
  size: number;

  query: string;
  matches: number[];
  current: number;

  scroll: {
    offset: number;
    bottom: boolean;
  };
};

export type LogsPayload = {
  logs: string;
  size: number;
  more: boolean;
};

import { autoScrollEpic } from './autoScrollEpic';
import { fetchLogsEpic } from './fetchLogsEpic';
import { updateLogsEpic } from './updateLogsEpic';

export const logsEpics = [autoScrollEpic, fetchLogsEpic, updateLogsEpic];

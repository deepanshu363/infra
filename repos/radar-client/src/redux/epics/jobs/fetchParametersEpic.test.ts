import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
} from '../../slices/jobs';
import { fetchParametersEpic } from './fetchParametersEpic';

ajaxGetEpicTester(
  { fetchParametersEpic },
  [
    { payload: { id: 123 }, url: 'JobTriggerConfig/GetJobParameters?id=123' },
    {
      payload: { id: 123, branch: 'FOO/BAR' },
      url: 'JobTriggerConfig/GetJobParameters?id=123&branch=FOO%2FBAR',
    },
  ],
  FETCH_PARAMETERS,
  FETCH_PARAMETERS_FULFILLED,
  FETCH_PARAMETERS_REJECTED,
  CANCEL,
  [
    {
      request: 'FROM_WEBHOOK' as const,
      state: { webhook: { id: 123 } },
      mapped: { id: 123 },
    },
    {
      request: 'FROM_WEBHOOK' as const,
      state: { webhook: { id: 123, branch: 'DUMMY' } },
      mapped: { id: 123, branch: 'DUMMY' },
    },
    {
      request: 'FROM_BUILD_NOW' as const,
      state: { buildNow: { id: 123 } },
      mapped: { id: 123 },
    },
    {
      request: 'FROM_BUILD_NOW' as const,
      state: { buildNow: { id: 123, branch: 'DUMMY' } },
      mapped: { id: 123, branch: 'DUMMY' },
    },
    {
      request: 'FROM_TRIGGER' as const,
      state: { triggers: { trigger: { TargetJobId: 123 } } },
      mapped: { id: 123 },
    },
    {
      request: 'FROM_TRIGGER' as const,
      state: { triggers: { trigger: { TargetJobId: 123, TargetBranch: 'DUMMY' } } },
      mapped: { id: 123, branch: 'DUMMY' },
    },
    {
      request: 'INVALID' as any,
      state: { webhook: { id: 123 } },
      error: 'Invalid data source while fetching job parameters',
    },
  ],
  [
    {
      request: 'FROM_WEBHOOK' as const,
      response: { parameters: [] },
      mapped: [],
    },
  ],
);

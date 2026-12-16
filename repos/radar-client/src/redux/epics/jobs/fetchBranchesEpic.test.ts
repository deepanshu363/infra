import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
} from '../../slices/jobs';
import { fetchBranchesEpic } from './fetchBranchesEpic';

ajaxGetEpicTester(
  { fetchBranchesEpic },
  [{ payload: 123, url: 'JobTriggerConfig/GetJobBranches?id=123' }],
  FETCH_BRANCHES,
  FETCH_BRANCHES_FULFILLED,
  FETCH_BRANCHES_REJECTED,
  CANCEL,
  [
    {
      request: 'FROM_WEBHOOK' as const,
      state: { webhook: { id: 123 } },
      mapped: 123,
    },
    {
      request: 'FROM_BUILD_NOW' as const,
      state: { buildNow: { id: 123 } },
      mapped: 123,
    },
    {
      request: 'FROM_TRIGGER' as const,
      state: { triggers: { trigger: { TargetJobId: 123 } } },
      mapped: 123,
    },
    {
      request: 'INVALID' as any,
      state: { webhook: { id: 123 } },
      error: 'Invalid data source while fetching job branches',
    },
  ],
);

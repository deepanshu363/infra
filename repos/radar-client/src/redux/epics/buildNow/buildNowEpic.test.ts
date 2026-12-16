import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { BUILD_NOW, BUILD_NOW_FULFILLED, BUILD_NOW_REJECTED } from '../../slices/buildNow';
import { buildNowEpic } from './buildNowEpic';
import { CANCEL } from '../../actions/cancel';

ajaxPostEpicTester(
  { buildNowEpic },
  'BuildSystemJob/trigger',
  BUILD_NOW,
  BUILD_NOW_FULFILLED,
  BUILD_NOW_REJECTED,
  CANCEL,
  [
    {
      state: { buildNow: { id: 123, branch: 'master', parameters: 'DUMMY' } },
      mapped: { Id: 123, Branch: 'master', Parameters: 'DUMMY' },
    },
  ],
  [
    {
      response: { JobUrl: 'DUMMY' },
      mapped: 'DUMMY',
    },
  ],
);

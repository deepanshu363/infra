import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import { RETAIN, RETAIN_FULFILLED, RETAIN_REJECTED } from '../../slices/build';

import { retainEpic, RETAIN_PERMANENTLY_API } from './retainEpic';

ajaxPostEpicTester(
  { retainEpic },
  RETAIN_PERMANENTLY_API,
  RETAIN,
  RETAIN_FULFILLED,
  RETAIN_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: { BuildRecordId: 123 },
    },
  ],
);

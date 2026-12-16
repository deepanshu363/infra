import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
} from '../../slices/build';
import { updateMilestoneEpic, UPDATE_MILESTONE_API } from './updateMilestoneEpic';

ajaxPostEpicTester(
  { updateMilestoneEpic },
  UPDATE_MILESTONE_API,
  UPDATE_MILESTONE,
  UPDATE_MILESTONE_FULFILLED,
  UPDATE_MILESTONE_REJECTED,
  CANCEL,
  [
    {
      state: {
        build: {
          report: { data: { BuildRecordID: 123 } },
          milestoneForm: { someField: 'someValue' },
        },
      },
      mapped: { BuildRecordId: 123, someField: 'someValue' },
    },
  ],
);

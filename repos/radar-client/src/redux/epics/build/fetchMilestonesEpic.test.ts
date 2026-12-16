import { ajaxGetEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_MILESTONES_FULFILLED,
  FETCH_BUILD_MILESTONES_REJECTED,
} from '../../slices/build';
import { fetchMilestonesEpic } from './fetchMilestonesEpic';

ajaxGetEpicTester(
  { fetchMilestonesEpic },
  [
    {
      url: 'Build/BuildMilestoneProgressions?BuildRecordId=123',
      payload: 123,
    },
  ],
  FETCH_BUILD_MILESTONES,
  FETCH_BUILD_MILESTONES_FULFILLED,
  FETCH_BUILD_MILESTONES_REJECTED,
  CANCEL,
  [
    {
      state: { build: { report: { data: { BuildRecordID: 123 } } } },
      mapped: 123,
    },
  ],
);

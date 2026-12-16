import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
} from '../../slices/launchpad';
import { updateComponentEpic, UPDATE_COMPONENT_API } from './updateComponentEpic';

ajaxPostEpicTester(
  { updateComponentEpic },
  UPDATE_COMPONENT_API,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  CANCEL,
  [
    {
      state: { launchpad: { component: { id: 123 } } },
      mapped: { id: 123 },
    },
  ],
);

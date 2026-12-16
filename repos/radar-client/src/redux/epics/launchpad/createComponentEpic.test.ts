import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
} from '../../slices/launchpad';
import { createComponentEpic, CREATE_COMPONENT_API } from './createComponentEpic';

ajaxPostEpicTester(
  { createComponentEpic },
  CREATE_COMPONENT_API,
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  CANCEL,
  [
    {
      state: { launchpad: { component: { id: 123 } } },
      mapped: { id: 123 },
    },
  ],
  [
    {
      response: { Id: 123 },
      mapped: 123,
    },
  ],
);

import { vi } from 'vitest';
import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { createTriggerEpic, CREATE_TRIGGER_API } from './createTriggerEpic';

vi.mock('../../slices/triggers/helpers', () => ({
  withAnyVersion: {
    asNull: vi.fn().mockImplementation(value => `AS_NULL(${value})`),
    asNumber: vi.fn().mockImplementation(value => `AS_NUMBER(${value})`),
  },
}));

ajaxPostEpicTester(
  { createTriggerEpic },
  CREATE_TRIGGER_API,
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  CANCEL,
  [
    {
      state: { triggers: { trigger: 'DUMMY' } },
      mapped: 'AS_NULL(DUMMY)',
    },
  ],
  [
    {
      response: 'DUMMY',
      mapped: 'AS_NUMBER(DUMMY)' as any,
    },
  ],
);

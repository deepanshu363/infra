import { vi } from 'vitest';
import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
} from '../../slices/triggers';
import { updateTriggerEpic, UPDATE_TRIGGER_API } from './updateTriggerEpic';

vi.mock('../../slices/triggers/helpers', () => ({
  withAnyVersion: {
    asNull: vi.fn().mockImplementation(value => `AS_NULL(${value})`),
    asNumber: vi.fn().mockImplementation(value => `AS_NUMBER(${value})`),
  },
}));

ajaxPostEpicTester(
  { updateTriggerEpic },
  UPDATE_TRIGGER_API,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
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

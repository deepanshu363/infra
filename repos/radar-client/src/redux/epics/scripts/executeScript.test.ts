import { ajaxPostEpicTester } from '../../../test/ajaxEpicTester';
import { CANCEL } from '../../actions/cancel';
import {
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
} from '../../slices/scripts';
import { executeScriptEpic, EXECUTE_SCRIPT_API } from './executeScriptEpic';

ajaxPostEpicTester(
  { executeScriptEpic },
  EXECUTE_SCRIPT_API,
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
  CANCEL,
  [
    {
      request: undefined,
      state: {
        scripts: { scriptName: 'DUMMY', parameters: { NAME: 'VALUE' } },
        servers: { selectedServers: [{ ProductId: 123 }, { ProductId: 456 }] },
      },
      mapped: { scriptName: 'DUMMY', parameters: { NAME: 'VALUE' }, productIds: [123, 456] },
    },
  ],
);

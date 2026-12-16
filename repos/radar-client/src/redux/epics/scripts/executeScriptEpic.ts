import { Api } from '../../helpers/types';
import { CANCEL } from '../../actions/cancel';
import { ajaxPostEpicFactory } from '../../helpers/ajaxEpicFactory';
import {
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
} from '../../slices/scripts';

export const EXECUTE_SCRIPT_API: Api = {
  action: 'execute scripts on',
  controller: 'server',
  method: 'bulkrunscript',
};

export const executeScriptEpic = ajaxPostEpicFactory(
  EXECUTE_SCRIPT_API,
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
  CANCEL,
  (_, state) => ({
    scriptName: state.scripts.scriptName,
    parameters: state.scripts.parameters,
    productIds: state.servers.selectedServers.map(s => s.ProductId),
  }),
);

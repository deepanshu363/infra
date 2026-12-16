import { combineEpics } from 'redux-observable';
import {
  createCloseAllToastsTest,
  createErrorToastTest,
  createSuccessToastTest,
} from '../../../test/epicTestCreators';
import { epicTester } from '../../../test/epicTester';
import {
  CREATE_COMPONENT,
  CREATE_COMPONENT_FULFILLED,
  CREATE_COMPONENT_REJECTED,
  CREATE_PRODUCT,
  CREATE_PRODUCT_FULFILLED,
  CREATE_PRODUCT_REJECTED,
  UPDATE_COMPONENT,
  UPDATE_COMPONENT_FULFILLED,
  UPDATE_COMPONENT_REJECTED,
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_VERSION,
  UPDATE_VERSION_FULFILLED,
  UPDATE_VERSION_REJECTED,
} from '../../slices/launchpad';
import { toastEpics } from './toastEpics';

const toastEpic = combineEpics(...toastEpics);

epicTester({ toastEpic }, [
  createCloseAllToastsTest({ CREATE_COMPONENT }),
  createSuccessToastTest({ CREATE_COMPONENT_FULFILLED }, 'component', 'created'),
  createErrorToastTest({ CREATE_COMPONENT_REJECTED }, 'component', 'creating'),
  createCloseAllToastsTest({ CREATE_PRODUCT }),
  createSuccessToastTest({ CREATE_PRODUCT_FULFILLED }, 'product', 'created'),
  createErrorToastTest({ CREATE_PRODUCT_REJECTED }, 'product', 'creating'),
  createCloseAllToastsTest({ MANAGE_VERSION: UPDATE_VERSION }),
  createSuccessToastTest(
    { MANAGE_VERSION_FULFILLED: UPDATE_VERSION_FULFILLED },
    'version',
    'updated',
  ),
  createErrorToastTest({ MANAGE_VERSION_REJECTED: UPDATE_VERSION_REJECTED }, 'version', 'updating'),
  createCloseAllToastsTest({ UPDATE_COMPONENT }),
  createSuccessToastTest({ UPDATE_COMPONENT_FULFILLED }, 'component', 'updated'),
  createErrorToastTest({ UPDATE_COMPONENT_REJECTED }, 'component', 'updating'),
  createCloseAllToastsTest({ UPDATE_PRODUCT }),
  createSuccessToastTest({ UPDATE_PRODUCT_FULFILLED }, 'product', 'updated'),
  createErrorToastTest({ UPDATE_PRODUCT_REJECTED }, 'product', 'updating'),
]);

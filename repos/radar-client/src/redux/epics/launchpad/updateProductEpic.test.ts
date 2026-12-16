import { epicTester } from '../../../test/epicTester';
import { CANCEL } from '../../actions/cancel';
import { REAUTHENTICATE } from '../../actions/user';
import {
  UPDATE_PRODUCT,
  UPDATE_PRODUCT_FULFILLED,
  UPDATE_PRODUCT_PAUSED,
  UPDATE_PRODUCT_REJECTED,
  UPDATE_PRODUCT_WITH_CONFIRMATION,
} from '../../slices/launchpad';
import { SHOW_CONFIRMATION_MODAL } from '../../slices/modals';
import { UPDATE_PRODUCT_API, updateProductEpic } from './updateProductEpic';

const state = {
  launchpad: {
    product: 'PAYLOAD',
  },
};

epicTester({ updateProductEpic }, [
  {
    name: 'should fulfill',
    hot: ['a', { a: UPDATE_PRODUCT() }],
    cold: ['-a', { a: { status: 200 } }],
    output: ['-a', { a: UPDATE_PRODUCT_FULFILLED() }],
    request: ['POST', UPDATE_PRODUCT_API, 'PAYLOAD'],
    state,
  },
  {
    name: 'should confirm',
    hot: ['a', { a: UPDATE_PRODUCT() }],
    cold: ['-#', undefined, { status: 409 }],
    output: [
      '-(ab)',
      {
        a: UPDATE_PRODUCT_PAUSED(),
        b: SHOW_CONFIRMATION_MODAL({
          title: 'Are you sure?',
          message:
            'You are about to reconfigure the Jenkins server instance for the selected product. ' +
            'It will take the instance several minutes to come back online.',
          callback: UPDATE_PRODUCT_WITH_CONFIRMATION,
        }),
      },
    ],
    request: ['POST', UPDATE_PRODUCT_API, 'PAYLOAD'],
    state,
  },
  {
    name: `HTTP 500 response`,
    hot: ['a', { a: UPDATE_PRODUCT() }],
    cold: ['-#', undefined, { status: 500 }],
    output: ['-a', { a: UPDATE_PRODUCT_REJECTED('Unknown error') }],
    request: ['POST', UPDATE_PRODUCT_API, 'PAYLOAD'],
    state,
  },
  {
    name: 'unauthorised request',
    hot: ['a', { a: UPDATE_PRODUCT() }],
    cold: ['-#', undefined, { status: 401 }],
    output: ['-a', { a: REAUTHENTICATE() }],
    request: ['POST', UPDATE_PRODUCT_API, 'PAYLOAD'],
    state,
  },
  {
    name: 'cancelled request',
    hot: ['ab', { a: UPDATE_PRODUCT(), b: CANCEL() }],
    cold: ['--a'],
    output: [''],
    request: ['POST', UPDATE_PRODUCT_API, 'PAYLOAD'],
    state,
  },
]);

import { Action } from '../../slices/build/types';
import { epicTester } from '../../../test/epicTester';
import { RETAIN_FULFILLED, RETAIN_REJECTED } from '../../slices/build';
import { retainResponseEpic } from './retainResponseEpic';
import { SHOW_MILESTONE_ACTIONS_MODAL } from '../../slices/modals';
import { TOAST_ERROR, TOAST_SUCCESS } from '../../slices/toast';

const action = (Type: Action['Type']) => ({
  Type,
  Build: null as any,
  Message: 'OOPS!',
  Name: 'DUMMY',
  Timestamp: 'NOW',
});

epicTester({ retainResponseEpic }, [
  {
    name: 'when fulfilled with error action',
    hot: [
      'a',
      {
        a: RETAIN_FULFILLED([action('Error')]),
      },
    ],
    output: [
      'a',
      {
        a: SHOW_MILESTONE_ACTIONS_MODAL({ type: 'Error', actions: [action('Error')] }),
      },
    ],
  },
  {
    name: 'when fulfilled with warning action',
    hot: [
      'a',
      {
        a: RETAIN_FULFILLED([action('Warning')]),
      },
    ],
    output: [
      'a',
      {
        a: SHOW_MILESTONE_ACTIONS_MODAL({ type: 'Warning', actions: [action('Warning')] }),
      },
    ],
  },
  {
    name: 'when fulfilled without action',
    hot: [
      'a',
      {
        a: RETAIN_FULFILLED([]),
      },
    ],
    output: [
      'a',
      {
        a: TOAST_SUCCESS({
          title: 'The selected artifact retention has been updated successfully.',
        }),
      },
    ],
  },
  {
    name: 'when rejected with error',
    hot: ['a', { a: RETAIN_REJECTED('OOPS!') }],
    output: [
      'a',
      {
        a: TOAST_ERROR({
          title: 'An error occurred while updating the selected artifact retention.',
          subtitle: 'OOPS!',
        }),
      },
    ],
  },
  {
    name: 'when rejected with error action',
    hot: [
      'a',
      {
        a: RETAIN_REJECTED([action('Error')]),
      },
    ],
    output: [
      'a',
      {
        a: SHOW_MILESTONE_ACTIONS_MODAL({ type: 'Error', actions: [action('Error')] }),
      },
    ],
  },
  {
    name: 'when rejected with warning action',
    hot: [
      'a',
      {
        a: RETAIN_REJECTED([action('Warning')]),
      },
    ],
    output: [
      'a',
      {
        a: SHOW_MILESTONE_ACTIONS_MODAL({ type: 'Warning', actions: [action('Warning')] }),
      },
    ],
  },
]);

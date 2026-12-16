import { epicTester } from '../../../test/epicTester';
import { FETCH_BUILDS_REJECTED } from '../../slices/builds';
import { toastEpic } from './toastEpic';
import { TOAST_ERROR } from '../../slices/toast';

epicTester({ toastEpic }, [
  {
    name: 'builds rejected without state',
    hot: ['a', { a: FETCH_BUILDS_REJECTED('foo') }],
    output: [''],
    state: {
      builds: {
        builds: null,
      },
    },
  },
  {
    name: 'builds rejected with state',
    hot: ['a', { a: FETCH_BUILDS_REJECTED('DUMMY') }],
    output: [
      'a',
      {
        a: TOAST_ERROR({
          title: 'An error occurred while fetching the selected builds.',
          subtitle: 'DUMMY',
        }),
      },
    ],
    state: {
      builds: {
        builds: [],
      },
    },
  },
]);

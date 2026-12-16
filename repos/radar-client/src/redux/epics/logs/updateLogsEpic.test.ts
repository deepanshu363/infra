import { epicTester } from '../../../test/epicTester';
import { FETCH_LOGS, FETCH_LOGS_FULFILLED } from '../../slices/logs';
import { updateLogsEpic } from './updateLogsEpic';

epicTester({ updateLogsEpic }, [
  {
    name: 'map from FETCH_LOGS_FULFILLED to FETCH_LOGS',
    hot: ['a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: true, size: 1 }) }],
    output: ['-'.repeat(4000) + 'a', { a: FETCH_LOGS() }],
  },
  {
    name: 'not map from FETCH_LOGS_FULFILLED when more is false',
    hot: ['a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: false, size: 1 }) }],
    output: [''],
  },
]);

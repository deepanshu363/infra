import { epicTester } from '../../../test/epicTester';
import { FETCH_LOGS_FULFILLED, SET_SCROLL_OFFSET } from '../../slices/logs';
import { autoScrollEpic } from './autoScrollEpic';

epicTester({ autoScrollEpic }, [
  {
    name: `map from FETCH_LOGS_FULFILLED to SET_SCROLL_OFFSET`,
    hot: ['a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: true, size: 1 }) }],
    output: ['a', { a: SET_SCROLL_OFFSET() }],
    state: { logs: { lines: [1, 2, 3], scroll: { bottom: true, offset: 0 } } },
  },
  {
    name: `not map from FETCH_LOGS_FULFILLED to SET_SCROLL_OFFSET when same offset`,
    hot: ['a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: true, size: 1 }) }],
    output: ['', {}],
    state: { logs: { lines: [1, 2, 3], scroll: { bottom: true, offset: 3 } } },
  },
  {
    name: `not map from FETCH_LOGS_FULFILLED to SET_SCROLL_OFFSET when not scrolled to bottom`,
    hot: ['a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: true, size: 1 }) }],
    output: ['', {}],
    state: { logs: { lines: [1, 2, 3], scroll: { bottom: false, offset: 0 } } },
  },
]);

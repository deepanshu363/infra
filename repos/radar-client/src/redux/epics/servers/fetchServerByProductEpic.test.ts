import { epicTester } from '../../../test/epicTester';
import { CANCEL } from '../../actions/cancel';
import { REAUTHENTICATE } from '../../actions/user';
import {
  FETCH_SERVER_BY_PRODUCT,
  FETCH_SERVER_FULFILLED,
  FETCH_SERVER_NOT_FOUND,
  FETCH_SERVER_REJECTED,
} from '../../slices/servers';
import { fetchServerByProductEpic, serverUrlProvider } from './fetchServerByProductEpic';
import { describe, expect, it } from 'vitest';

epicTester({ fetchServerByProductEpic }, [
  {
    name: 'should fulfill',
    hot: ['a', { a: FETCH_SERVER_BY_PRODUCT(123) }],
    cold: ['-a', { a: { status: 200, response: {} } }],
    output: ['-a', { a: FETCH_SERVER_FULFILLED({} as any) }],
    request: ['GET', expect.any(Function), 123],
  },
  {
    name: 'should confirm',
    hot: ['a', { a: FETCH_SERVER_BY_PRODUCT(123) }],
    cold: ['-#', undefined, { status: 404 }],
    output: ['-a', { a: FETCH_SERVER_NOT_FOUND() }],
    request: ['GET', expect.any(Function), 123],
  },
  {
    name: `HTTP 500 response`,
    hot: ['a', { a: FETCH_SERVER_BY_PRODUCT(123) }],
    cold: ['-#', undefined, { status: 500 }],
    output: ['-a', { a: FETCH_SERVER_REJECTED('Unknown error') }],
    request: ['GET', expect.any(Function), 123],
  },
  {
    name: 'unauthorised request',
    hot: ['a', { a: FETCH_SERVER_BY_PRODUCT(123) }],
    cold: ['-#', undefined, { status: 401 }],
    output: ['-a', { a: REAUTHENTICATE() }],
    request: ['GET', expect.any(Function), 123],
  },
  {
    name: 'cancelled request',
    hot: ['ab', { a: FETCH_SERVER_BY_PRODUCT(123), b: CANCEL() }],
    cold: ['--a'],
    output: [''],
    request: ['GET', expect.any(Function), 123],
  },
]);

describe('serverUrlProvider', () => {
  it('should return url', () => {
    expect(serverUrlProvider(123)).toBe('product/server?productId=123');
  });
});

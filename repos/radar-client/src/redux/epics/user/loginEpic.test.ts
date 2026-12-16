import { epicTester } from '../../../test/epicTester';
import { LOGIN, LOGIN_FULFILLED, LOGIN_REJECTED } from '../../slices/user';
import { loginEpic } from './loginEpic';

const state = {
  user: {
    signInForm: {
      username: 'test user',
      password: 'test pass',
    },
  },
};

epicTester({ loginEpic }, [
  {
    name: 'should fulfill',
    hot: ['a', { a: LOGIN('test return url') }],
    cold: [
      '-a',
      { a: { status: 200, response: { Token: 'test token', ExpiryDate: 'test expiry' } } },
    ],
    output: ['-a', { a: LOGIN_FULFILLED({ Token: 'test token', ExpiryDate: 'test expiry' }) }],
    request: [
      'POST',
      'Membership/Authenticate',
      {
        username: 'test user',
        password: 'test pass',
      } as any,
    ],
    state,
  },
  {
    name: `HTTP 500 response`,
    hot: ['a', { a: LOGIN('test return url') }],
    cold: ['-#', undefined, { status: 500 }],
    output: ['-a', { a: LOGIN_REJECTED('An error occurred while signing you in.') }],
    request: [
      'POST',
      'Membership/Authenticate',
      {
        username: 'test user',
        password: 'test pass',
      } as any,
    ],
    state,
  },
]);

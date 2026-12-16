import { epicTester } from '../../../test/epicTester';
import {
  FETCH_LOGS,
  FETCH_LOGS_FULFILLED,
  FETCH_LOGS_REJECTED,
  RESET_LOGS,
} from '../../slices/logs';
import { fetchLogsEpic } from './fetchLogsEpic';
import { REAUTHENTICATE } from '../../actions/user';
import { vi } from 'vitest';

const state = {
  build: { report: { data: { BuildRecordID: 123 } } },
  logs: { size: 456 },
};

epicTester({ fetchLogsEpic }, [
  {
    name: `successful GET request`,
    hot: ['a', { a: FETCH_LOGS() }],
    cold: [
      '-a',
      {
        a: {
          status: 200,
          response: 'DUMMY',
          xhr: {
            getResponseHeader: vi
              .fn()
              .mockImplementationOnce(() => 123)
              .mockImplementationOnce(() => true),
          },
        },
      },
    ],
    output: ['-a', { a: FETCH_LOGS_FULFILLED({ logs: 'DUMMY', more: true, size: 123 }) }],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
  {
    name: `503 GET response`,
    hot: ['a', { a: FETCH_LOGS() }],
    cold: ['-#', undefined, { status: 503 }],
    output: ['-a', { a: FETCH_LOGS_REJECTED('Unable to connect to the build system') }],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
  {
    name: `500 GET response`,
    hot: ['a', { a: FETCH_LOGS() }],
    cold: ['-#', undefined, { status: 500 }],
    output: ['-a', { a: FETCH_LOGS_REJECTED('Unknown error') }],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
  {
    name: `404 GET response`,
    hot: ['a', { a: FETCH_LOGS() }],
    cold: ['-#', undefined, { status: 404, xhr: { response: '{ "Error": "OOPS" }' } }],
    output: ['-a', { a: FETCH_LOGS_REJECTED('OOPS') }],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
  {
    name: `unauthorized GET response`,
    hot: ['a', { a: FETCH_LOGS() }],
    cold: ['-#', undefined, { status: 401 }],
    output: ['-a', { a: REAUTHENTICATE() }],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
  {
    name: `cancelled GET request`,
    hot: ['ab', { a: FETCH_LOGS(), b: RESET_LOGS() }],
    cold: ['--a'],
    output: [''],
    request: ['GET', 'Build/ConsoleLog?BuildRecordId=123&Start=456'],
    state,
  },
]);

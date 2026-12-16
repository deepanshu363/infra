import { ajaxGetEpicFactory, ajaxPostEpicFactory } from './ajaxEpicFactory';
import { CANCEL } from '../actions/cancel';
import { createAction } from '@reduxjs/toolkit';
import { epicTester } from '../../test/epicTester';
import { REAUTHENTICATE } from '../actions/user';

type EpicTestMethod = {
  name: 'GET' | 'POST';
  factory: typeof ajaxGetEpicFactory | typeof ajaxPostEpicFactory;
};

const getEpicTestMethod: EpicTestMethod = {
  name: 'GET',
  factory: ajaxGetEpicFactory,
};

const postEpicTestMethod: EpicTestMethod = {
  name: 'POST',
  factory: ajaxPostEpicFactory,
};

const createTest = (method: EpicTestMethod): Parameters<typeof epicTester> => {
  const pending = createAction<number>('pending');
  const fulfilled = createAction<string>('fulfilled');
  const rejected = createAction<string>('rejected');
  const epic = method.factory('Foo', pending, fulfilled, rejected);
  return [
    { [`AJAX ${method.name}`]: epic },
    [
      {
        name: `successful ${method.name} request`,
        hot: ['a', { a: pending(123) }],
        cold: ['-a', { a: { status: 200, response: 'ABC' } }],
        output: ['-a', { a: fulfilled('ABC') }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `500 ${method.name} request with response in Message`,
        hot: ['a', { a: pending(123) }],
        cold: ['-#', undefined, { status: 500, response: { Message: 'oops' } }],
        output: ['-a', { a: rejected('oops') }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `500 ${method.name} request with response in Error`,
        hot: ['a', { a: pending(123) }],
        cold: ['-#', undefined, { status: 500, response: { Error: 'oops' } }],
        output: ['-a', { a: rejected('oops') }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `500 ${method.name} request with response`,
        hot: ['a', { a: pending(123) }],
        cold: ['-#', undefined, { status: 500, response: 'oops' }],
        output: ['-a', { a: rejected('oops') }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `500 ${method.name} request or response`,
        hot: ['a', { a: pending(123) }],
        cold: ['-#', undefined, { status: 500 }],
        output: ['-a', { a: rejected('Unknown error') }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `unauthorized ${method.name} request`,
        hot: ['a', { a: pending(123) }],
        cold: ['-#', undefined, { status: 401 }],
        output: ['-a', { a: REAUTHENTICATE() }],
        request: [method.name, 'Foo', 123],
      },
      {
        name: `cancelled ${method.name} request`,
        hot: ['ab', { a: pending(123), b: CANCEL() }],
        cold: ['--a'],
        output: [''],
        request: [method.name, 'Foo', 123],
      },
    ],
  ];
};

epicTester(...createTest(getEpicTestMethod));
epicTester(...createTest(postEpicTestMethod));

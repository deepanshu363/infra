import { describe, expect, it } from 'vitest';
import reducer, {
  BUILD_NOW,
  BUILD_NOW_FULFILLED,
  BUILD_NOW_REJECTED,
  initialState,
  RESET_BUILD_NOW,
  SET_BUILD_NOW_STEP,
  SET_PARAMETER_VALUE,
  SET_SELECTED_BRANCH,
  SET_SELECTED_JOB,
} from '.';
import { FETCH_PARAMETERS_FULFILLED } from '../jobs';
import { Job } from '../jobs/types';
import { BuildNowState } from './types';

describe('Redux jobs reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle SET_SELECTED_JOB when multibranch', () => {
    expect(
      reducer(initialState, SET_SELECTED_JOB({ Id: 123, Type: 'mb pipeline' } as Job)),
    ).toEqual({ ...initialState, id: 123, multibranch: true });
  });

  it('should handle SET_SELECTED_JOB when not multibranch', () => {
    expect(reducer(initialState, SET_SELECTED_JOB({ Id: 123, Type: 'pipeline' } as Job))).toEqual({
      ...initialState,
      id: 123,
      multibranch: false,
    });
  });

  it('should handle SET_SELECTED_BRANCH', () => {
    expect(reducer(initialState, SET_SELECTED_BRANCH('DUMMY'))).toEqual({
      ...initialState,
      branch: 'DUMMY',
    });
  });

  it('should handle SET_PARAMETER_VALUE', () => {
    expect(
      reducer(
        { ...initialState, parameters: { foo: 'bar' } },
        SET_PARAMETER_VALUE({ Key: 'DUMMY', Value: 'VALUE' }),
      ),
    ).toEqual({
      ...initialState,
      parameters: {
        foo: 'bar',
        DUMMY: 'VALUE',
      },
    });
  });

  it('should handle SET_BUILD_NOW_STEP(0)', () => {
    expect(
      reducer(
        { ...initialState, id: 123, branch: 'master', error: 'OOPS', url: 'http://example.com/' },
        SET_BUILD_NOW_STEP(0),
      ),
    ).toEqual(initialState);
  });

  it('should handle SET_BUILD_NOW_STEP(1)', () => {
    expect(
      reducer(
        { ...initialState, id: 123, branch: 'master', error: 'OOPS', url: 'http://example.com/' },
        SET_BUILD_NOW_STEP(1),
      ),
    ).toEqual({ ...initialState, id: 123 });
  });

  it('should handle SET_BUILD_NOW_STEP(2)', () => {
    expect(
      reducer(
        { ...initialState, id: 123, branch: 'master', error: 'OOPS', url: 'http://example.com/' },
        SET_BUILD_NOW_STEP(2),
      ),
    ).toEqual({ ...initialState, id: 123, branch: 'master' });
  });

  it('should handle BUILD_NOW', () => {
    expect(
      reducer({ ...initialState, error: 'OOPS', url: 'http://example.com/' }, BUILD_NOW()),
    ).toEqual({ ...initialState, building: true });
  });

  it('should handle BUILD_NOW_FULFILLED', () => {
    expect(
      reducer({ ...initialState, building: true }, BUILD_NOW_FULFILLED('http://example.com/')),
    ).toEqual({ ...initialState, url: 'http://example.com/' });
  });

  it('should handle BUILD_NOW_REJECTED', () => {
    expect(reducer({ ...initialState, building: true }, BUILD_NOW_REJECTED('OOPS!'))).toEqual({
      ...initialState,
      error: 'OOPS!',
    });
  });

  it('should handle BUILD_NOW_REJECTED', () => {
    const state: BuildNowState = {
      ...initialState,
      id: 123,
      branch: 'master',
      multibranch: true,
      parameters: { foo: 'bar' },
      building: true,
      error: 'OOPS!',
      url: 'http://example.com/',
    };
    expect(reducer(state, RESET_BUILD_NOW())).toEqual(initialState);
  });

  it('should handle FETCH_PARAMETERS_FULFILLED', () => {
    expect(
      reducer(
        initialState,
        FETCH_PARAMETERS_FULFILLED([
          {
            name: 'NAME1',
            default: 'DEFAULT1',
            description: 'DESCRIPTION1',
            choices: null,
            type: 'StringParameterDefinition',
          },
          {
            name: 'NAME2',
            default: '',
            description: 'DESCRIPTION2',
            choices: null,
            type: 'StringParameterDefinition',
          },
        ]),
      ),
    ).toEqual({
      ...initialState,
      parameters: {
        NAME1: 'DEFAULT1',
        NAME2: '',
      },
    });
  });
});

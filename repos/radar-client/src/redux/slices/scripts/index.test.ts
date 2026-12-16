import { describe, expect, it } from 'vitest';
import {
  initialState,
  FETCH_SCRIPTS,
  FETCH_SCRIPTS_FULFILLED,
  FETCH_SCRIPTS_REJECTED,
  EXECUTE_SCRIPT,
  EXECUTE_SCRIPT_FULFILLED,
  EXECUTE_SCRIPT_REJECTED,
  SET_SELECTED_SCRIPT,
  SET_PARAMETER_VALUE,
  SET_SCRIPTS_STEP,
  RESET_SCRIPTS,
} from '.';
import reducer from '.';

describe('Redux scripts reducer', () => {
  const scripts = [{ Name: 'DUMMY', Parameters: ['P1', 'P2'] }];
  const results = {
    error: '',
    success: [{ error: null, productId: 123, result: 'OK' }],
  };
  const stepsState = {
    ...initialState,
    scriptName: 'DUMMY',
    parameters: { foo: '123' },
    results,
  };

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_SCRIPTS', () => {
    expect(
      reducer(
        {
          ...initialState,
          error: 'ERROR',
          scripts,
          scriptName: 'DUMMY',
          parameters: { name: 'value' },
        },
        FETCH_SCRIPTS(),
      ),
    ).toEqual({
      ...initialState,
      fetching: true,
    });
  });

  it('should handle FETCH_SCRIPTS_FULFILLED', () => {
    expect(reducer({ ...initialState, fetching: true }, FETCH_SCRIPTS_FULFILLED(scripts))).toEqual({
      ...initialState,
      scripts,
    });
  });

  it('should handle FETCH_SCRIPTS_REJECTED', () => {
    expect(reducer({ ...initialState, fetching: true }, FETCH_SCRIPTS_REJECTED('ERROR'))).toEqual({
      ...initialState,
      error: 'ERROR',
    });
  });

  it('should handle EXECUTE_SCRIPT', () => {
    expect(
      reducer({ ...initialState, results: { error: 'ERROR', success: [] } }, EXECUTE_SCRIPT()),
    ).toEqual({
      ...initialState,
      executing: true,
    });
  });

  it('should handle EXECUTE_SCRIPT_FULFILLED', () => {
    expect(
      reducer({ ...initialState, executing: true }, EXECUTE_SCRIPT_FULFILLED(results.success)),
    ).toEqual({ ...initialState, results });
  });

  it('should handle EXECUTE_SCRIPT_REJECTED', () => {
    expect(reducer({ ...initialState, executing: true }, EXECUTE_SCRIPT_REJECTED('ERROR'))).toEqual(
      { ...initialState, results: { error: 'ERROR', success: [] } },
    );
  });

  it('should handle SET_SELECTED_SCRIPT', () => {
    expect(reducer({ ...initialState, scripts }, SET_SELECTED_SCRIPT('DUMMY'))).toEqual({
      ...initialState,
      scripts,
      scriptName: 'DUMMY',
      parameters: { P1: '', P2: '' },
    });
  });

  it('should handle SET_PARAMETER_VALUE', () => {
    expect(
      reducer(
        { ...initialState, parameters: { foo: 'bar' } },
        SET_PARAMETER_VALUE({ Name: 'NAME', Value: 'VALUE' }),
      ),
    ).toEqual({ ...initialState, parameters: { foo: 'bar', NAME: 'VALUE' } });
  });

  it('should handle SET_SCRIPTS_STEP(1)', () => {
    expect(reducer(stepsState, SET_SCRIPTS_STEP(1))).toEqual({
      ...stepsState,
      results: initialState.results,
    });
  });

  it('should handle SET_SCRIPTS_STEP(0)', () => {
    expect(reducer(stepsState, SET_SCRIPTS_STEP(0))).toEqual(initialState);
  });

  it('should handle RESET_SCRIPTS', () => {
    expect(
      reducer(
        {
          fetching: true,
          error: 'oops',
          scripts: [{ Name: 'foo', Parameters: ['bar'] }],
          executing: true,
          results: {
            success: [{ error: 'oops', productId: 123, result: null }],
            error: 'foo',
          },
          scriptName: 'foo',
          parameters: { bar: '123' },
        },
        RESET_SCRIPTS(),
      ),
    ).toEqual(initialState);
  });
});

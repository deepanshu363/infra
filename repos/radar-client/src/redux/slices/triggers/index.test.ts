import { describe, expect, it } from 'vitest';
import reducer, {
  ADD_TRIGGER_PARAMETER,
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
  REMOVE_TRIGGER_PARAMETER,
  REPLACE_TRIGGER_PARAMETER,
  SET_TRIGGER_NAME,
  SET_TRIGGER_PARAMETER_VALUE,
  SET_TRIGGER_SOURCE_COMPONENT,
  SET_TRIGGER_SOURCE_MILESTONE,
  SET_TRIGGER_SOURCE_PRODUCT,
  SET_TRIGGER_SOURCE_VERSION,
  SET_TRIGGER_TARGET_BRANCH,
  SET_TRIGGER_TARGET_COMPONENT,
  SET_TRIGGER_TARGET_JOB,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
} from '.';
import { FETCH_TRIGGERS, FETCH_TRIGGERS_FULFILLED, FETCH_TRIGGERS_REJECTED, initialState } from '.';
import { Parameter } from '../jobs/types';
import { SHOW_EDIT_TRIGGER_MODAL } from '../modals';
import { mockTrigger } from './mocks';

const otherTrigger = { ...mockTrigger, Id: 123 };

describe('Redux triggers reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_TRIGGERS', () => {
    expect(
      reducer(
        { ...initialState, productId: 123, triggers: [mockTrigger], configs: ['A', 'B'] },
        FETCH_TRIGGERS(123),
      ),
    ).toEqual({
      ...initialState,
      fetchingTriggers: true,
      productId: 123,
      triggers: [mockTrigger],
      configs: ['A', 'B'],
    });
  });

  it('should handle FETCH_TRIGGERS with product change', () => {
    expect(
      reducer(
        { ...initialState, productId: 234, triggers: [mockTrigger], configs: ['A', 'B'] },
        FETCH_TRIGGERS(123),
      ),
    ).toEqual({
      ...initialState,
      fetchingTriggers: true,
      productId: 123,
    });
  });

  it('should handle FETCH_TRIGGERS_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingTriggers: true },
        FETCH_TRIGGERS_FULFILLED({
          Triggers: [mockTrigger],
          Configs: ['A', 'B', 'C'],
        }),
      ),
    ).toEqual({ ...initialState, triggers: [mockTrigger], configs: ['A', 'B', 'C'] });
  });

  it('should handle FETCH_TRIGGERS_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetchingTriggers: true }, FETCH_TRIGGERS_REJECTED('OOPS')),
    ).toEqual({ ...initialState, fetchingTriggersError: 'OOPS' });
  });

  it('should handle SET_TRIGGER_NAME', () => {
    expect(reducer(initialState, SET_TRIGGER_NAME('DUMMY'))).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, Name: 'DUMMY' },
    });
  });

  it('should handle SET_TRIGGER_SOURCE_PRODUCT', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            SourceConfigId: 456,
            SourceComponentId: 456,
          },
        },
        SET_TRIGGER_SOURCE_PRODUCT('123'),
      ),
    ).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, SourceProductId: 123 },
    });
  });

  it('should handle SET_TRIGGER_SOURCE_COMPONENT', () => {
    expect(
      reducer(
        { ...initialState, trigger: { ...initialState.trigger, SourceComponentId: 456 } },
        SET_TRIGGER_SOURCE_COMPONENT('123'),
      ),
    ).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, SourceConfigId: 123 },
    });
  });

  it('should handle SET_TRIGGER_SOURCE_VERSION', () => {
    expect(reducer(initialState, SET_TRIGGER_SOURCE_VERSION('123'))).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, SourceComponentId: 123 },
    });
  });

  it('should handle SET_TRIGGER_SOURCE_MILESTONE', () => {
    expect(reducer(initialState, SET_TRIGGER_SOURCE_MILESTONE('123'))).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, SourceMilestoneId: 123 },
    });
  });

  it('should handle SET_TRIGGER_TARGET_COMPONENT', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            TargetJobId: 456,
            TargetBranch: 'DUMMY',
          },
        },
        SET_TRIGGER_TARGET_COMPONENT('123'),
      ),
    ).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, TargetConfigId: 123 },
    });
  });

  it('should handle SET_TRIGGER_TARGET_JOB', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            TargetBranch: 'DUMMY',
          },
        },
        SET_TRIGGER_TARGET_JOB('123'),
      ),
    ).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, TargetJobId: 123 },
    });
  });

  it('should handle SET_TRIGGER_TARGET_BRANCH', () => {
    expect(reducer(initialState, SET_TRIGGER_TARGET_BRANCH('DUMMY'))).toEqual({
      ...initialState,
      trigger: { ...initialState.trigger, TargetBranch: 'DUMMY' },
    });
  });

  it('should handle SET_TRIGGER_PARAMETER_VALUE', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            Parameters: [
              { Key: 'NAME1', Value: 'VALUE' },
              { Key: 'NAME2', Value: 'OTHER' },
            ],
          },
        },
        SET_TRIGGER_PARAMETER_VALUE({ Key: 'NAME1', Value: 'DUMMY' }),
      ),
    ).toEqual({
      ...initialState,
      trigger: {
        ...initialState.trigger,
        Parameters: [
          { Key: 'NAME1', Value: 'DUMMY' },
          { Key: 'NAME2', Value: 'OTHER' },
        ],
      },
      parsedParameters: [
        { Key: 'NAME1', Value: [{ type: 'literal', value: 'DUMMY' }] },
        { Key: 'NAME2', Value: [{ type: 'literal', value: 'OTHER' }] },
      ],
    });
  });

  it('should handle ADD_TRIGGER_PARAMETER', () => {
    expect(
      reducer(
        initialState,
        ADD_TRIGGER_PARAMETER({ name: 'NAME', default: 123 } as unknown as Parameter),
      ),
    ).toEqual({
      ...initialState,
      trigger: {
        ...initialState.trigger,
        Parameters: [{ Key: 'NAME', Value: '123' }],
      },
      parsedParameters: [{ Key: 'NAME', Value: [{ type: 'literal', value: '123' }] }],
    });
  });

  it('should handle REPLACE_TRIGGER_PARAMETER', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            Parameters: [
              { Key: 'NAME1', Value: 'VALUE' },
              { Key: 'NAME2', Value: 'OTHER' },
            ],
          },
        },
        REPLACE_TRIGGER_PARAMETER({
          name: 'NAME1',
          parameter: { name: 'NAME', default: 'DUMMY' } as unknown as Parameter,
        }),
      ),
    ).toEqual({
      ...initialState,
      trigger: {
        ...initialState.trigger,
        Parameters: [
          { Key: 'NAME', Value: 'DUMMY' },
          { Key: 'NAME2', Value: 'OTHER' },
        ],
      },
      parsedParameters: [
        { Key: 'NAME', Value: [{ type: 'literal', value: 'DUMMY' }] },
        { Key: 'NAME2', Value: [{ type: 'literal', value: 'OTHER' }] },
      ],
    });
  });

  it('should handle REMOVE_TRIGGER_PARAMETER', () => {
    expect(
      reducer(
        {
          ...initialState,
          trigger: {
            ...initialState.trigger,
            Parameters: [
              { Key: 'NAME1', Value: 'VALUE' },
              { Key: 'NAME2', Value: 'OTHER' },
            ],
          },
        },
        REMOVE_TRIGGER_PARAMETER('NAME1'),
      ),
    ).toEqual({
      ...initialState,
      trigger: {
        ...initialState.trigger,
        Parameters: [{ Key: 'NAME2', Value: 'OTHER' }],
      },
      parsedParameters: [{ Key: 'NAME2', Value: [{ type: 'literal', value: 'OTHER' }] }],
    });
  });

  it('should handle CREATE_TRIGGER', () => {
    expect(reducer(initialState, CREATE_TRIGGER())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle CREATE_TRIGGER_FULFILLED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_TRIGGER_FULFILLED(mockTrigger)),
    ).toEqual({
      ...initialState,
      triggers: [mockTrigger],
    });
  });

  it('should handle CREATE_TRIGGER_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_TRIGGER_REJECTED('OOPS'))).toEqual(
      initialState,
    );
  });

  it('should handle UPDATE_TRIGGER', () => {
    expect(reducer(initialState, UPDATE_TRIGGER())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_TRIGGER_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          triggers: [{ ...mockTrigger, Name: 'ZZZ' }, otherTrigger],
        },
        UPDATE_TRIGGER_FULFILLED(mockTrigger),
      ),
    ).toEqual({
      ...initialState,
      triggers: [mockTrigger, otherTrigger],
    });
  });

  it('should handle UPDATE_TRIGGER_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_TRIGGER_REJECTED('OOPS'))).toEqual(
      initialState,
    );
  });

  it('should handle UPDATE_TRIGGER', () => {
    expect(reducer(initialState, UPDATE_TRIGGER())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_TRIGGER_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, triggers: [{ ...mockTrigger, Name: 'ZZZ' }] },
        UPDATE_TRIGGER_FULFILLED(mockTrigger),
      ),
    ).toEqual({
      ...initialState,
      triggers: [mockTrigger],
    });
  });

  it('should handle UPDATE_TRIGGER_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_TRIGGER_REJECTED('OOPS'))).toEqual(
      initialState,
    );
  });

  it('should handle DELETE_TRIGGER', () => {
    expect(reducer(initialState, DELETE_TRIGGER(mockTrigger))).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle DELETE_TRIGGER_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, triggers: [mockTrigger, otherTrigger] },
        DELETE_TRIGGER_FULFILLED(mockTrigger),
      ),
    ).toEqual({
      ...initialState,
      triggers: [otherTrigger],
    });
  });

  it('should handle DELETE_TRIGGER_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, DELETE_TRIGGER_REJECTED('OOPS'))).toEqual(
      initialState,
    );
  });

  it('should handle SHOW_EDIT_TRIGGER_MODAL for creating', () => {
    expect(reducer({ ...initialState, trigger: mockTrigger }, SHOW_EDIT_TRIGGER_MODAL())).toEqual(
      initialState,
    );
  });

  it('should handle SHOW_EDIT_TRIGGER_MODAL for editing', () => {
    expect(
      reducer({ ...initialState, triggers: [mockTrigger] }, SHOW_EDIT_TRIGGER_MODAL(1)),
    ).toEqual({
      ...initialState,
      triggers: [mockTrigger],
      trigger: mockTrigger,
    });
  });
});

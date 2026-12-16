import { describe, expect, it } from 'vitest';
import reducer, {
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
  initialState,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  TOGGLE_CONFIGURATION_TYPE,
  FETCH_BUILD_CONFIGURATION,
  SET_BUILD_CONFIGURATION_VALUE_KEY,
  SET_BUILD_CONFIGURATION_VALUE_VALUE,
  SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION,
  SET_BUILD_CONFIGURATION_GROUP_NAME,
  SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION,
} from '.';
import {
  SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL,
} from '../modals';
import {
  mock_configuration_groups,
  mock_configuration_values,
} from '../../../test/mocks/configuration';

describe('Redux build configuration admin reducer', () => {
  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle FETCH_BUILD_CONFIGURATION', () => {
    expect(reducer(initialState, FETCH_BUILD_CONFIGURATION())).toEqual(initialState);
  });

  it('should handle FETCH_BUILD_CONFIGURATION_VALUES', () => {
    expect(reducer(initialState, FETCH_BUILD_CONFIGURATION_VALUES())).toEqual({
      ...initialState,
      fetchingValues: true,
    });
  });

  it('should handle FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingValues: true },
        FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED(mock_configuration_values),
      ),
    ).toEqual({ ...initialState, values: mock_configuration_values });
  });

  it('should handle FETCH_BUILD_CONFIGURATION_VALUES_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, fetchingValues: true },
        FETCH_BUILD_CONFIGURATION_VALUES_REJECTED('OOPS!'),
      ),
    ).toEqual({
      ...initialState,
      fetchingValuesError: true,
      fetchingValuesErrorResponse: 'OOPS!',
    });
  });

  it('should handle SET_BUILD_CONFIGURATION_VALUE_KEY', () => {
    expect(reducer(initialState, SET_BUILD_CONFIGURATION_VALUE_KEY('DUMMY'))).toEqual({
      ...initialState,
      value: { ...initialState.value, NewKey: 'DUMMY' },
    });
  });

  it('should handle SET_BUILD_CONFIGURATION_VALUE_VALUE', () => {
    expect(reducer(initialState, SET_BUILD_CONFIGURATION_VALUE_VALUE('DUMMY'))).toEqual({
      ...initialState,
      value: { ...initialState.value, Value: 'DUMMY' },
    });
  });

  it('should handle SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION', () => {
    expect(reducer(initialState, SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      value: { ...initialState.value, Description: 'DUMMY' },
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_VALUE', () => {
    expect(reducer(initialState, CREATE_BUILD_CONFIGURATION_VALUE())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED', () => {
    const value = {
      Key: '',
      NewKey: '1',
      Value: '2',
      Description: '3',
      Groups: [],
    };
    expect(
      reducer(
        { ...initialState, managing: true, value },
        CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      value,
      values: [
        {
          Key: '1',
          NewKey: '1',
          Value: '2',
          Description: '3',
          Groups: [],
        },
      ],
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_VALUE_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        CREATE_BUILD_CONFIGURATION_VALUE_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_VALUE', () => {
    expect(reducer(initialState, UPDATE_BUILD_CONFIGURATION_VALUE())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          values: mock_configuration_values,
          value: {
            Key: 'mock key 1',
            NewKey: 'mock key 1',
            Value: 'mock updated value 1',
            Description: 'mock updated description 1',
            Groups: ['mock group c'],
          },
        },
        UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      values: [
        {
          Key: 'mock key 1',
          NewKey: 'mock key 1',
          Value: 'mock updated value 1',
          Description: 'mock updated description 1',
          Groups: ['mock group c'],
        },
        mock_configuration_values[1],
      ],
      value: {
        Key: 'mock key 1',
        NewKey: 'mock key 1',
        Value: 'mock updated value 1',
        Description: 'mock updated description 1',
        Groups: ['mock group c'],
      },
    });
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED with new key', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          values: mock_configuration_values,
          value: {
            Key: 'mock key 1',
            NewKey: 'mock updated key 1',
            Value: 'mock updated value 1',
            Description: 'mock updated description 1',
            Groups: ['mock group c'],
          },
        },
        UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      values: [
        {
          Key: 'mock updated key 1',
          NewKey: 'mock updated key 1',
          Value: 'mock updated value 1',
          Description: 'mock updated description 1',
          Groups: ['mock group c'],
        },
        mock_configuration_values[1],
      ],
      value: {
        Key: 'mock key 1',
        NewKey: 'mock updated key 1',
        Value: 'mock updated value 1',
        Description: 'mock updated description 1',
        Groups: ['mock group c'],
      },
    });
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle DELETE_BUILD_CONFIGURATION_VALUE', () => {
    expect(
      reducer(initialState, DELETE_BUILD_CONFIGURATION_VALUE(mock_configuration_values[0])),
    ).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, values: mock_configuration_values },
        DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED(mock_configuration_values[0]),
      ),
    ).toEqual({
      ...initialState,
      values: [mock_configuration_values[1]],
    });
  });

  it('should handle DELETE_BUILD_CONFIGURATION_VALUE_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        DELETE_BUILD_CONFIGURATION_VALUE_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle FETCH_BUILD_CONFIGURATION_GROUPS', () => {
    expect(reducer(initialState, FETCH_BUILD_CONFIGURATION_GROUPS())).toEqual({
      ...initialState,
      fetchingGroups: true,
    });
  });

  it('should handle FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, fetchingGroups: true },
        FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED(mock_configuration_groups),
      ),
    ).toEqual({ ...initialState, groups: mock_configuration_groups });
  });

  it('should handle FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, fetchingGroups: true },
        FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED('OOPS!'),
      ),
    ).toEqual({
      ...initialState,
      fetchingGroupsError: true,
      fetchingGroupsErrorResponse: 'OOPS!',
    });
  });

  it('should handle SET_BUILD_CONFIGURATION_GROUP_NAME', () => {
    expect(reducer(initialState, SET_BUILD_CONFIGURATION_GROUP_NAME('DUMMY'))).toEqual({
      ...initialState,
      group: { ...initialState.group, NewName: 'DUMMY' },
    });
  });

  it('should handle SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION', () => {
    expect(reducer(initialState, SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      group: { ...initialState.group, Description: 'DUMMY' },
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_GROUP', () => {
    expect(reducer(initialState, CREATE_BUILD_CONFIGURATION_GROUP())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED', () => {
    const group = { Name: '', NewName: 'A', Description: 'AAA' };
    expect(
      reducer(
        { ...initialState, managing: true, group },
        CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      group,
      groups: [{ Name: 'A', NewName: 'A', Description: 'AAA' }],
    });
  });

  it('should handle CREATE_BUILD_CONFIGURATION_GROUP_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        CREATE_BUILD_CONFIGURATION_GROUP_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_GROUP', () => {
    expect(reducer(initialState, UPDATE_BUILD_CONFIGURATION_GROUP())).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: mock_configuration_groups,
          values: mock_configuration_values,
          group: {
            Name: 'mock group a',
            NewName: 'mock group c',
            Description: 'mock group description c',
          },
        },
        UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED(),
      ),
    ).toEqual({
      ...initialState,
      groups: [
        { Name: 'mock group c', NewName: 'mock group c', Description: 'mock group description c' },
        mock_configuration_groups[1],
      ],
      group: {
        Name: 'mock group a',
        NewName: 'mock group c',
        Description: 'mock group description c',
      },
      values: [
        {
          Key: 'mock key 1',
          Value: 'mock value 1',
          Description: 'mock description 1',
          Groups: ['mock group c'],
        },
        { ...mock_configuration_values[1], Groups: ['mock group c', 'mock group b'] },
      ],
    });
  });

  it('should handle UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle DELETE_BUILD_CONFIGURATION_GROUP', () => {
    expect(
      reducer(initialState, DELETE_BUILD_CONFIGURATION_GROUP(mock_configuration_groups[0])),
    ).toEqual({
      ...initialState,
      managing: true,
    });
  });

  it('should handle DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          groups: mock_configuration_groups,
          values: mock_configuration_values,
        },
        DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED(mock_configuration_groups[0]),
      ),
    ).toEqual({
      ...initialState,
      groups: [mock_configuration_groups[1]],
      values: [
        { ...mock_configuration_values[0], Groups: [] },
        { ...mock_configuration_values[1], Groups: ['mock group b'] },
      ],
    });
  });

  it('should handle DELETE_BUILD_CONFIGURATION_GROUP_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        DELETE_BUILD_CONFIGURATION_GROUP_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP', () => {
    expect(
      reducer(
        initialState,
        ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP({ Key: '1', Group: 'B', CloseModal: false }),
      ),
    ).toEqual({ ...initialState, managing: true });
  });

  it('should handle ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, values: mock_configuration_values },
        ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED({
          Key: 'mock key 1',
          Group: 'mock group b',
          CloseModal: false,
        }),
      ),
    ).toEqual({
      ...initialState,
      values: [
        {
          Key: 'mock key 1',
          Value: 'mock value 1',
          Description: 'mock description 1',
          Groups: ['mock group a', 'mock group b'],
        },
        mock_configuration_values[1],
      ],
    });
  });

  it('should handle ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP', () => {
    expect(
      reducer(
        initialState,
        REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP({ Key: '1', Group: 'A', CloseModal: false }),
      ),
    ).toEqual({ ...initialState, managing: true });
  });

  it('should handle REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED', () => {
    expect(
      reducer(
        { ...initialState, managing: true, values: mock_configuration_values },
        REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED({
          Key: 'mock key 1',
          Group: 'mock group a',
          CloseModal: false,
        }),
      ),
    ).toEqual({
      ...initialState,
      values: [
        { Key: 'mock key 1', Value: 'mock value 1', Description: 'mock description 1', Groups: [] },
        mock_configuration_values[1],
      ],
    });
  });

  it('should handle REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED', () => {
    expect(
      reducer(
        { ...initialState, managing: true },
        REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED('OOPS!'),
      ),
    ).toEqual(initialState);
  });

  it('should handle TOGGLE_CONFIGURATION_TYPE to vakue', () => {
    expect(reducer({ ...initialState, type: 'Group' }, TOGGLE_CONFIGURATION_TYPE())).toEqual(
      initialState,
    );
  });

  it('should handle TOGGLE_CONFIGURATION_TYPE to group', () => {
    expect(reducer(initialState, TOGGLE_CONFIGURATION_TYPE())).toEqual({
      ...initialState,
      type: 'Group',
    });
  });

  it('should handle SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL when create', () => {
    expect(
      reducer(
        { ...initialState, group: mock_configuration_groups[0] },
        SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL(),
      ),
    ).toEqual(initialState);
  });

  it('should handle SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL when edit', () => {
    expect(
      reducer(
        { ...initialState, group: mock_configuration_groups[0] },
        SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL(mock_configuration_groups[1]),
      ),
    ).toEqual({
      ...initialState,
      group: {
        Name: 'mock group b',
        NewName: 'mock group b',
        Description: 'mock group b description',
      },
    });
  });

  it('should handle SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL when create', () => {
    expect(
      reducer(
        { ...initialState, value: mock_configuration_values[0] },
        SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL(),
      ),
    ).toEqual(initialState);
  });

  it('should handle SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL when edit', () => {
    expect(
      reducer(
        { ...initialState, value: mock_configuration_values[0] },
        SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL(mock_configuration_values[0]),
      ),
    ).toEqual({
      ...initialState,
      value: {
        Key: 'mock key 1',
        NewKey: 'mock key 1',
        Value: 'mock value 1',
        Description: 'mock description 1',
        Groups: ['mock group a'],
      },
    });
  });
});

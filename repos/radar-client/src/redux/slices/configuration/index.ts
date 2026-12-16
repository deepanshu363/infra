import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import {
  ConfigurationGroup,
  ConfigurationState,
  ConfigurationValue,
  UpdateGroupRequest,
} from './types';
import {
  SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL,
  SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL,
} from '../modals';
import { createGroup, createValue } from './helpers';

const newValue = {
  Key: '',
  Value: '',
  Description: '',
  Groups: [],
};

const newGroup = {
  Name: '',
  NewName: '',
  Description: '',
};

export const initialState: ConfigurationState = {
  value: newValue,
  values: [],
  fetchingValues: false,
  fetchingValuesError: false,
  fetchingValuesErrorResponse: '',
  group: newGroup,
  groups: [],
  fetchingGroups: false,
  fetchingGroupsError: false,
  fetchingGroupsErrorResponse: '',
  managing: false,
  type: 'Value',
};

export const slice = createSlice({
  name: 'admin/configuration',
  initialState,
  reducers: {
    FETCH_BUILD_CONFIGURATION: () => {
      // will fetch both the values and groups
    },
    FETCH_BUILD_CONFIGURATION_VALUES: state => {
      state.fetchingValues = true;
      state.fetchingValuesError = false;
      state.fetchingValuesErrorResponse = '';
    },
    FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED: (
      state,
      action: PayloadAction<ConfigurationValue[]>,
    ) => {
      state.fetchingValues = false;
      state.values = action.payload;
    },
    FETCH_BUILD_CONFIGURATION_VALUES_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingValues = false;
      state.fetchingValuesError = true;
      state.fetchingValuesErrorResponse = action.payload;
    },
    SET_BUILD_CONFIGURATION_VALUE_KEY: (state, action: PayloadAction<string>) => {
      state.value.NewKey = action.payload;
    },
    SET_BUILD_CONFIGURATION_VALUE_VALUE: (state, action: PayloadAction<string>) => {
      state.value.Value = action.payload;
    },
    SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.value.Description = action.payload;
    },
    CREATE_BUILD_CONFIGURATION_VALUE: state => {
      state.managing = true;
    },
    CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED: state => {
      state.managing = false;
      state.values.push(createValue(state.value));
    },
    CREATE_BUILD_CONFIGURATION_VALUE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_BUILD_CONFIGURATION_VALUE: state => {
      state.managing = true;
    },
    UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED: state => {
      state.managing = false;
      state.values = state.values.map(v => {
        if (v.Key === state.value.Key) {
          return createValue(state.value);
        } else {
          return v;
        }
      });
    },
    UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_BUILD_CONFIGURATION_VALUE: (state, _: PayloadAction<ConfigurationValue>) => {
      state.managing = true;
    },
    DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED: (
      state,
      action: PayloadAction<ConfigurationValue>,
    ) => {
      state.managing = false;
      state.values = state.values.filter(v => v.Key !== action.payload.Key);
    },
    DELETE_BUILD_CONFIGURATION_VALUE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    FETCH_BUILD_CONFIGURATION_GROUPS: state => {
      state.fetchingGroups = true;
      state.fetchingGroupsError = false;
      state.fetchingGroupsErrorResponse = '';
    },
    FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED: (
      state,
      action: PayloadAction<ConfigurationGroup[]>,
    ) => {
      state.fetchingGroups = false;
      state.groups = action.payload.sort((a, b) => a.Name.localeCompare(b.Name));
    },
    FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingGroups = false;
      state.fetchingGroupsError = true;
      state.fetchingGroupsErrorResponse = action.payload;
    },
    SET_BUILD_CONFIGURATION_GROUP_NAME: (state, action: PayloadAction<string>) => {
      state.group.NewName = action.payload;
    },
    SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.group.Description = action.payload;
    },
    CREATE_BUILD_CONFIGURATION_GROUP: state => {
      state.managing = true;
    },
    CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED: state => {
      state.managing = false;
      state.groups.push(createGroup(state.group));
    },
    CREATE_BUILD_CONFIGURATION_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_BUILD_CONFIGURATION_GROUP: state => {
      state.managing = true;
    },
    UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED: state => {
      state.managing = false;
      state.groups = state.groups.map(g => {
        if (g.Name === state.group.Name) {
          return createGroup(state.group);
        } else {
          return g;
        }
      });
      state.values = state.values.map(v => ({
        ...v,
        Groups: v.Groups.map(vg => {
          if (vg === state.group.Name && state.group.NewName !== undefined) {
            return state.group.NewName;
          } else {
            return vg;
          }
        }),
      }));
    },
    UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_BUILD_CONFIGURATION_GROUP: (state, _: PayloadAction<ConfigurationGroup>) => {
      state.managing = true;
    },
    DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED: (
      state,
      action: PayloadAction<ConfigurationGroup>,
    ) => {
      state.managing = false;
      state.groups = state.groups.filter(g => g.Name !== action.payload.Name);
      state.values = state.values.map(v => ({
        ...v,
        Groups: v.Groups.filter(vg => vg !== action.payload.Name),
      }));
    },
    DELETE_BUILD_CONFIGURATION_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP: (state, _: PayloadAction<UpdateGroupRequest>) => {
      state.managing = true;
    },
    ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED: (
      state,
      action: PayloadAction<UpdateGroupRequest>,
    ) => {
      state.managing = false;
      state.values = state.values.map(v => {
        if (v.Key === action.payload.Key) {
          return {
            ...v,
            Groups: [...v.Groups, action.payload.Group],
          };
        } else {
          return v;
        }
      });
    },
    ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP: (state, _: PayloadAction<UpdateGroupRequest>) => {
      state.managing = true;
    },
    REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED: (
      state,
      action: PayloadAction<UpdateGroupRequest>,
    ) => {
      state.managing = false;
      state.values = state.values.map(v => {
        if (v.Key === action.payload.Key) {
          return {
            ...v,
            Groups: v.Groups.filter(g => g !== action.payload.Group),
          };
        } else {
          return v;
        }
      });
    },
    REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    TOGGLE_CONFIGURATION_TYPE: state => {
      state.type = state.type === 'Value' ? 'Group' : 'Value';
    },
  },
  extraReducers: builder => {
    builder.addCase(SHOW_EDIT_BUILD_CONFIGURATION_GROUP_MODAL, (state, action) => {
      state.group = action.payload
        ? { ...action.payload, NewName: action.payload.Name }
        : { ...newGroup };
    });
    builder.addCase(SHOW_EDIT_BUILD_CONFIGURATION_VALUE_MODAL, (state, action) => {
      state.value = action.payload
        ? { ...action.payload, NewKey: action.payload.Key }
        : { ...newValue };
    });
  },
});

export const {
  FETCH_BUILD_CONFIGURATION,
  FETCH_BUILD_CONFIGURATION_VALUES,
  FETCH_BUILD_CONFIGURATION_VALUES_FULFILLED,
  FETCH_BUILD_CONFIGURATION_VALUES_REJECTED,
  SET_BUILD_CONFIGURATION_VALUE_KEY,
  SET_BUILD_CONFIGURATION_VALUE_VALUE,
  SET_BUILD_CONFIGURATION_VALUE_DESCRIPTION,
  CREATE_BUILD_CONFIGURATION_VALUE,
  CREATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  CREATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  UPDATE_BUILD_CONFIGURATION_VALUE,
  UPDATE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_VALUE_REJECTED,
  DELETE_BUILD_CONFIGURATION_VALUE,
  DELETE_BUILD_CONFIGURATION_VALUE_FULFILLED,
  DELETE_BUILD_CONFIGURATION_VALUE_REJECTED,
  FETCH_BUILD_CONFIGURATION_GROUPS,
  FETCH_BUILD_CONFIGURATION_GROUPS_FULFILLED,
  FETCH_BUILD_CONFIGURATION_GROUPS_REJECTED,
  SET_BUILD_CONFIGURATION_GROUP_NAME,
  SET_BUILD_CONFIGURATION_GROUP_DESCRIPTION,
  CREATE_BUILD_CONFIGURATION_GROUP,
  CREATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  CREATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  UPDATE_BUILD_CONFIGURATION_GROUP,
  UPDATE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  UPDATE_BUILD_CONFIGURATION_GROUP_REJECTED,
  DELETE_BUILD_CONFIGURATION_GROUP,
  DELETE_BUILD_CONFIGURATION_GROUP_FULFILLED,
  DELETE_BUILD_CONFIGURATION_GROUP_REJECTED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_FULFILLED,
  ADD_BUILD_CONFIGURATION_VALUE_TO_GROUP_REJECTED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_FULFILLED,
  REMOVE_BUILD_CONFIGURATION_VALUE_FROM_GROUP_REJECTED,
  TOGGLE_CONFIGURATION_TYPE,
} = slice.actions;

export default slice.reducer;

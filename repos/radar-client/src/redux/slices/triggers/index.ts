import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { KeyValuePair } from '../../../types/kvp';
import { Parameter } from '../jobs/types';
import { parseTriggerParameters, withAnyVersion } from './helpers';
import { ReplaceParameterPayload } from '../webhook/types';
import { SHOW_EDIT_TRIGGER_MODAL } from '../modals';
import { Trigger, TriggersResponsePayload, TriggersState } from './types';

const newTrigger: Trigger = {
  Id: 0,
  Name: '',
  SourceProductId: 0,
  SourceProductName: '',
  SourceConfigId: 0,
  SourceConfigName: '',
  SourceComponentId: 0,
  SourceComponentName: '',
  SourceMilestoneId: 0,
  SourceMilestoneName: '',
  TargetConfigId: 0,
  TargetConfigName: '',
  TargetJobId: 0,
  TargetJobName: '',
  TargetBranch: undefined,
  Parameters: [],
};

export const initialState: TriggersState = {
  // The product id of the loaded triggers
  productId: 0,
  // The trigger being created or edited in the modal dialog
  trigger: newTrigger,
  // Whether a request create, update or delete is in progress
  managing: false,
  // The list of available triggers
  triggers: [],
  // The list of available dynamically configured parameters
  configs: [],
  // Whether the list of triggers is being loaded
  fetchingTriggers: false,
  // The error that occurred while loading the list of triggers
  fetchingTriggersError: '',
  // The list of parsed parameters where the string literals
  // dynamically configured parameters have been separated
  parsedParameters: [],
};

export const slice = createSlice({
  name: 'triggers',
  initialState,
  reducers: {
    FETCH_TRIGGERS: (state, action: PayloadAction<number>) => {
      state.fetchingTriggers = true;
      state.fetchingTriggersError = '';
      if (action.payload !== state.productId) {
        state.triggers = [];
        state.configs = [];
        state.productId = action.payload;
      }
    },
    FETCH_TRIGGERS_FULFILLED: (state, action: PayloadAction<TriggersResponsePayload>) => {
      state.fetchingTriggers = false;
      state.triggers = action.payload.Triggers.map(withAnyVersion.asNumber);
      state.configs = action.payload.Configs.sort();
    },
    FETCH_TRIGGERS_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetchingTriggers = false;
      state.fetchingTriggersError = action.payload;
    },
    SET_TRIGGER_NAME: (state, action: PayloadAction<string>) => {
      state.trigger.Name = action.payload;
    },
    SET_TRIGGER_SOURCE_COMPONENT: (state, action: PayloadAction<string>) => {
      state.trigger.SourceConfigId = Number(action.payload);
      state.trigger.SourceComponentId = 0;
    },
    SET_TRIGGER_SOURCE_PRODUCT: (state, action: PayloadAction<string>) => {
      state.trigger.SourceProductId = Number(action.payload);
      state.trigger.SourceConfigId = 0;
      state.trigger.SourceComponentId = 0;
    },
    SET_TRIGGER_SOURCE_VERSION: (state, action: PayloadAction<string>) => {
      state.trigger.SourceComponentId = Number(action.payload);
    },
    SET_TRIGGER_SOURCE_MILESTONE: (state, action: PayloadAction<string>) => {
      state.trigger.SourceMilestoneId = Number(action.payload);
    },
    SET_TRIGGER_TARGET_COMPONENT: (state, action: PayloadAction<string>) => {
      state.trigger.TargetConfigId = Number(action.payload);
      state.trigger.TargetJobId = 0;
      state.trigger.TargetBranch = undefined;
    },
    SET_TRIGGER_TARGET_JOB: (state, action: PayloadAction<string>) => {
      state.trigger.TargetJobId = Number(action.payload);
      state.trigger.TargetBranch = undefined;
    },
    SET_TRIGGER_TARGET_BRANCH: (state, action: PayloadAction<string>) => {
      state.trigger.TargetBranch = action.payload;
    },
    SET_TRIGGER_PARAMETER_VALUE: (state, action: PayloadAction<KeyValuePair<string, string>>) => {
      state.trigger.Parameters = state.trigger.Parameters.map(p => {
        if (p.Key === action.payload.Key) {
          return action.payload;
        } else {
          return p;
        }
      });
      state.parsedParameters = parseTriggerParameters(state.trigger.Parameters, state.configs);
    },
    ADD_TRIGGER_PARAMETER: (state, action: PayloadAction<Parameter>) => {
      state.trigger.Parameters.push({
        Key: action.payload.name,
        Value: String(action.payload.default),
      });
      state.parsedParameters = parseTriggerParameters(state.trigger.Parameters, state.configs);
    },
    REPLACE_TRIGGER_PARAMETER: (state, action: PayloadAction<ReplaceParameterPayload>) => {
      state.trigger.Parameters = state.trigger.Parameters.map(p => {
        if (p.Key === action.payload.name) {
          return {
            Key: action.payload.parameter.name,
            Value: String(action.payload.parameter.default),
          };
        } else {
          return p;
        }
      });
      state.parsedParameters = parseTriggerParameters(state.trigger.Parameters, state.configs);
    },
    REMOVE_TRIGGER_PARAMETER: (state, action: PayloadAction<string>) => {
      state.trigger.Parameters = state.trigger.Parameters.filter(p => p.Key !== action.payload);
      state.parsedParameters = parseTriggerParameters(state.trigger.Parameters, state.configs);
    },
    CREATE_TRIGGER: state => {
      state.managing = true;
    },
    CREATE_TRIGGER_FULFILLED: (state, action: PayloadAction<Trigger>) => {
      state.managing = false;
      state.triggers.push(action.payload);
    },
    CREATE_TRIGGER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_TRIGGER: state => {
      state.managing = true;
    },
    UPDATE_TRIGGER_FULFILLED: (state, action: PayloadAction<Trigger>) => {
      state.managing = false;
      state.triggers = state.triggers.map(t => {
        if (t.Id === action.payload.Id) {
          return action.payload;
        } else {
          return t;
        }
      });
    },
    UPDATE_TRIGGER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_TRIGGER: (state, _: PayloadAction<Trigger>) => {
      state.managing = true;
    },
    DELETE_TRIGGER_FULFILLED: (state, action: PayloadAction<Trigger>) => {
      state.managing = false;
      state.triggers = state.triggers.filter(t => t.Id !== action.payload.Id);
    },
    DELETE_TRIGGER_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
  },
  extraReducers: builder => {
    builder.addCase(SHOW_EDIT_TRIGGER_MODAL, (state, action) => {
      if (action.payload) {
        state.trigger = state.triggers.find(t => t.Id === action.payload)!;
        state.parsedParameters = parseTriggerParameters(state.trigger.Parameters, state.configs);
      } else {
        state.trigger = { ...newTrigger };
        state.parsedParameters = [];
      }
    });
  },
});

export const {
  FETCH_TRIGGERS,
  FETCH_TRIGGERS_FULFILLED,
  FETCH_TRIGGERS_REJECTED,
  SET_TRIGGER_NAME,
  SET_TRIGGER_SOURCE_PRODUCT,
  SET_TRIGGER_SOURCE_COMPONENT,
  SET_TRIGGER_SOURCE_VERSION,
  SET_TRIGGER_SOURCE_MILESTONE,
  SET_TRIGGER_TARGET_COMPONENT,
  SET_TRIGGER_TARGET_JOB,
  SET_TRIGGER_TARGET_BRANCH,
  SET_TRIGGER_PARAMETER_VALUE,
  ADD_TRIGGER_PARAMETER,
  REPLACE_TRIGGER_PARAMETER,
  REMOVE_TRIGGER_PARAMETER,
  CREATE_TRIGGER,
  CREATE_TRIGGER_FULFILLED,
  CREATE_TRIGGER_REJECTED,
  UPDATE_TRIGGER,
  UPDATE_TRIGGER_FULFILLED,
  UPDATE_TRIGGER_REJECTED,
  DELETE_TRIGGER,
  DELETE_TRIGGER_FULFILLED,
  DELETE_TRIGGER_REJECTED,
} = slice.actions;

export default slice.reducer;

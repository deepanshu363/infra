import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { FETCH_PARAMETERS_FULFILLED } from '../jobs';
import { Parameter } from '../jobs/types';
import { ReplaceParameterPayload, UpdateParameterPayload, WebhookState } from './types';
import { SHOW_WEBHOOK_URL_MODAL } from '../modals';

// Generate a webhook URL given the state of this redux slice
const getUrl = (state: WebhookState) => {
  let url = import.meta.env.VITE_API_SERVER;
  url += `BuildSystemJob/WebhookJobTrigger?jobId=${state.id}`;
  if (Boolean(state.branch)) {
    url += '&branch=' + encodeURIComponent(state.branch);
  }
  if (state.parameters.length) {
    url += '&';
    url += state.parameters
      .map(p => {
        let parameter = encodeURIComponent(p.name) + '=';
        if (p.value) {
          parameter += encodeURIComponent(p.value);
        }
        return parameter;
      })
      .join('&');
  }
  return url;
};

export const initialState: WebhookState = {
  // The job id
  id: 0,
  // The branch for a multibranch job or an empty string otherwise
  branch: '',
  // The URL to display
  url: '',
  // A list of selected parameters and their values.
  // The job may have more available parameters than
  // those stored here, but those are available in the `jobs` slice.
  parameters: [],
};

export const slice = createSlice({
  name: 'webhook',
  initialState,
  reducers: {
    SET_BRANCH: (state, action: PayloadAction<string>) => {
      state.branch = action.payload;
      state.url = getUrl(state);
    },
    ADD_PARAMETER: (state, action: PayloadAction<Parameter>) => {
      state.parameters.push({
        ...action.payload,
        value: action.payload.default,
      });
      state.url = getUrl(state);
    },
    UPDATE_PARAMETER: (state, action: PayloadAction<UpdateParameterPayload>) => {
      state.parameters = state.parameters.map(p => {
        if (p.name === action.payload.name) {
          return {
            ...p,
            value: action.payload.value,
          };
        }
        return p;
      });
      state.url = getUrl(state);
    },
    REPLACE_PARAMETER: (state, action: PayloadAction<ReplaceParameterPayload>) => {
      state.parameters = state.parameters.map(p => {
        if (p.name === action.payload.name) {
          return {
            ...action.payload.parameter,
            value: action.payload.parameter.default,
          };
        } else {
          return p;
        }
      });
      state.url = getUrl(state);
    },
    REMOVE_PARAMETER: (state, action: PayloadAction<string>) => {
      state.parameters = state.parameters.filter(p => p.name !== action.payload);
      state.url = getUrl(state);
    },
    RESET: state => ({
      ...initialState,
      id: state.id,
    }),
  },
  extraReducers: builder => {
    // Pre-fill the url when the modal is first loaded
    builder.addCase(SHOW_WEBHOOK_URL_MODAL, (state, action) => {
      state.id = action.payload;
      state.url = getUrl(state);
    });
    /**
     * Update the list of existing parameters when a new list of parameters is loaded.
     *
     * The method preserves any parameter selection that the user
     * has performed as much as reasonably possible when switching branches.
     *
     * After switching branches:
     * - if the parameter no longer exists, it is removed
     * - the definition is replaced for parameters that still exist
     * - the value is preserved for strings and booleans
     * - the value is preserved for choices only if the choice is still valid
     * - otherwise the value is reset to the new default
     */
    builder.addCase(FETCH_PARAMETERS_FULFILLED, (state, action) => {
      state.parameters = state.parameters
        .filter(old => action.payload.map(i => i.name).indexOf(old.name) > -1)
        .map(old => {
          const parameter = action.payload.find(i => i.name === old.name)!;
          let value = old.value;
          if (parameter.choices) {
            if (!value || parameter.choices.indexOf(value) === -1) {
              value = parameter.default;
            }
          }
          return { ...parameter, value };
        });
      state.url = getUrl(state);
    });
  },
});

export const {
  SET_BRANCH,
  ADD_PARAMETER,
  UPDATE_PARAMETER,
  REPLACE_PARAMETER,
  REMOVE_PARAMETER,
  RESET,
} = slice.actions;

export default slice.reducer;

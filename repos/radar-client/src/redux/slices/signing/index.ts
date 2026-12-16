import { createSlice, PayloadAction } from '@reduxjs/toolkit';
import { HIDE_MODAL } from '../modals';
import { KeyValuePair } from '../../../types/kvp';
import {
  SigningCertificate,
  SigningConfig,
  SigningData,
  SigningScreen,
  SigningService,
  SigningState,
  SigningType,
} from './types';

const newCertificate: SigningCertificate = {
  Id: 0,
  Name: '',
  PublicCert: '',
  KeyContainer: '',
  Hash: '',
  Description: '',
  DescriptionUrl: '',
  ExpirationDate: '',
  SelfSigned: false,
};

const newConfig: SigningConfig = {
  Id: 0,
  Name: '',
  CustomCert: '',
  CertificateName: '',
  CertificateId: 0,
  TypeName: '',
  TypeId: 0,
};

const newService: SigningService = {
  Id: 0,
  Name: '',
  Url: '',
  Description: '',
  IsCloud: true,
};

const newType: SigningType = {
  Id: 0,
  Name: '',
  Description: '',
  HostedOn: '',
  FileDifference: false,
  ServiceName: '',
  ServiceId: 0,
};

export const initialState: SigningState = {
  screen: 'configs',
  managing: false,
  fetching: false,
  data: {
    Certificates: [],
    Configs: [],
    Services: [],
    Types: [],
  },
  error: '',
  certificate: { ...newCertificate },
  config: { ...newConfig },
  service: { ...newService },
  type: { ...newType },
  filePaths: [],
  code: '',
};

export const slice = createSlice({
  name: 'signing',
  initialState,
  reducers: {
    SET_SIGNING_SCREEN: (state, action: PayloadAction<SigningScreen>) => {
      state.screen = action.payload;
    },
    FETCH_SIGNING_DATA: state => {
      state.fetching = true;
      state.error = '';
    },
    FETCH_SIGNING_DATA_FULFILLED: (state, action: PayloadAction<SigningData>) => {
      state.fetching = false;
      state.data = action.payload;
    },
    FETCH_SIGNING_DATA_REJECTED: (state, action: PayloadAction<string>) => {
      state.fetching = false;
      state.error = action.payload;
    },
    SHOW_EDIT_SIGNING_CERT_MODAL: (state, action: PayloadAction<number | undefined>) => {
      if (action.payload) {
        state.certificateOperation = 'edit';
        state.certificate = state.data.Certificates.find(c => c.Id === action.payload)!;
      } else {
        state.certificateOperation = 'create';
        state.certificate = { ...newCertificate };
      }
    },
    SHOW_EDIT_SIGNING_CONFIG_MODAL: (state, action: PayloadAction<number | undefined>) => {
      if (action.payload) {
        state.configOperation = 'edit';
        state.config = state.data.Configs.find(c => c.Id === action.payload)!;
      } else {
        state.configOperation = 'create';
        state.config = { ...newConfig };
      }
    },
    SHOW_EDIT_SIGNING_SERVICE_MODAL: (state, action: PayloadAction<number | undefined>) => {
      if (action.payload) {
        state.serviceOperation = 'edit';
        state.service = state.data.Services.find(c => c.Id === action.payload)!;
      } else {
        state.serviceOperation = 'create';
        state.service = { ...newService };
      }
    },
    SHOW_EDIT_SIGNING_TYPE_MODAL: (state, action: PayloadAction<number | undefined>) => {
      if (action.payload) {
        state.typeOperation = 'edit';
        state.type = state.data.Types.find(c => c.Id === action.payload)!;
      } else {
        state.typeOperation = 'create';
        state.type = { ...newType };
      }
    },
    CREATE_CERTIFICATE: state => {
      state.managing = true;
    },
    CREATE_CERTIFICATE_FULFILLED: (state, action: PayloadAction<SigningCertificate>) => {
      state.managing = false;
      state.certificateOperation = undefined;
      state.data.Certificates.push(action.payload);
    },
    CREATE_CERTIFICATE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_CERTIFICATE: state => {
      state.managing = true;
    },
    UPDATE_CERTIFICATE_FULFILLED: (state, action: PayloadAction<SigningCertificate>) => {
      state.managing = false;
      state.certificateOperation = undefined;
      state.data.Certificates = state.data.Certificates.map(c => {
        if (c.Id === action.payload.Id) {
          return action.payload;
        } else {
          return c;
        }
      });
    },
    UPDATE_CERTIFICATE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_CERTIFICATE: (state, _: PayloadAction<SigningCertificate>) => {
      state.managing = true;
    },
    DELETE_CERTIFICATE_FULFILLED: (state, action: PayloadAction<SigningCertificate>) => {
      state.managing = false;
      state.data.Certificates = state.data.Certificates.filter(c => c.Id != action.payload.Id);
    },
    DELETE_CERTIFICATE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    CREATE_CONFIG: state => {
      state.managing = true;
    },
    CREATE_CONFIG_FULFILLED: (state, action: PayloadAction<SigningConfig>) => {
      state.managing = false;
      state.configOperation = undefined;
      state.data.Configs.push(action.payload);
    },
    CREATE_CONFIG_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_CONFIG: state => {
      state.managing = true;
    },
    UPDATE_CONFIG_FULFILLED: (state, action: PayloadAction<SigningConfig>) => {
      state.managing = false;
      state.configOperation = undefined;
      state.data.Configs = state.data.Configs.map(c => {
        if (c.Id === action.payload.Id) {
          return action.payload;
        } else {
          return c;
        }
      });
    },
    UPDATE_CONFIG_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_CONFIG: (state, _: PayloadAction<SigningConfig>) => {
      state.managing = true;
    },
    DELETE_CONFIG_FULFILLED: (state, action: PayloadAction<SigningConfig>) => {
      state.managing = false;
      state.data.Configs = state.data.Configs.filter(c => c.Id != action.payload.Id);
    },
    DELETE_CONFIG_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    CREATE_SERVICE: state => {
      state.managing = true;
    },
    CREATE_SERVICE_FULFILLED: (state, action: PayloadAction<SigningService>) => {
      state.managing = false;
      state.serviceOperation = undefined;
      state.data.Services.push(action.payload);
    },
    CREATE_SERVICE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_SERVICE: state => {
      state.managing = true;
    },
    UPDATE_SERVICE_FULFILLED: (state, action: PayloadAction<SigningService>) => {
      state.managing = false;
      state.serviceOperation = undefined;
      state.data.Services = state.data.Services.map(s => {
        if (s.Id === action.payload.Id) {
          return action.payload;
        } else {
          return s;
        }
      });
    },
    UPDATE_SERVICE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_SERVICE: (state, _: PayloadAction<SigningService>) => {
      state.managing = true;
    },
    DELETE_SERVICE_FULFILLED: (state, action: PayloadAction<SigningService>) => {
      state.managing = false;
      state.data.Services = state.data.Services.filter(s => s.Id != action.payload.Id);
    },
    DELETE_SERVICE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    CREATE_TYPE: state => {
      state.managing = true;
    },
    CREATE_TYPE_FULFILLED: (state, action: PayloadAction<SigningType>) => {
      state.managing = false;
      state.typeOperation = undefined;
      state.data.Types.push(action.payload);
    },
    CREATE_TYPE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    UPDATE_TYPE: state => {
      state.managing = true;
    },
    UPDATE_TYPE_FULFILLED: (state, action: PayloadAction<SigningType>) => {
      state.managing = false;
      state.typeOperation = undefined;
      state.data.Types = state.data.Types.map(t => {
        if (t.Id === action.payload.Id) {
          return action.payload;
        } else {
          return t;
        }
      });
    },
    UPDATE_TYPE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    DELETE_TYPE: (state, _: PayloadAction<SigningType>) => {
      state.managing = true;
    },
    DELETE_TYPE_FULFILLED: (state, action: PayloadAction<SigningType>) => {
      state.managing = false;
      state.data.Types = state.data.Types.filter(t => t.Id != action.payload.Id);
    },
    DELETE_TYPE_REJECTED: (state, _: PayloadAction<string>) => {
      state.managing = false;
    },
    SET_CERTIFICATE_NAME: (state, action: PayloadAction<string>) => {
      state.certificate.Name = action.payload;
    },
    SET_CERTIFICATE_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.certificate.Description = action.payload;
    },
    SET_CERTIFICATE_HASH: (state, action: PayloadAction<string>) => {
      state.certificate.Hash = action.payload;
    },
    SET_CERTIFICATE_EXPIRATION_DATE: (state, action: PayloadAction<string>) => {
      state.certificate.ExpirationDate = action.payload;
    },
    SET_CERTIFICATE_SELF_SIGNED: (state, action: PayloadAction<boolean>) => {
      state.certificate.SelfSigned = action.payload;
    },
    SET_CERTIFICATE_PUBLIC_CERT: (state, action: PayloadAction<string>) => {
      state.certificate.PublicCert = action.payload;
    },
    SET_CERTIFICATE_KEY_CONTAINER: (state, action: PayloadAction<string>) => {
      state.certificate.KeyContainer = action.payload;
    },
    SET_CERTIFICATE_DESCRIPTION_URL: (state, action: PayloadAction<string>) => {
      state.certificate.DescriptionUrl = action.payload;
    },
    SET_CONFIG_NAME: (state, action: PayloadAction<string>) => {
      state.config.Name = action.payload;
    },
    SET_CONFIG_TYPE: (state, action: PayloadAction<string>) => {
      const type = state.data.Types.find(type => String(type.Id) === action.payload);
      if (type) {
        state.config.TypeId = type.Id;
        state.config.TypeName = type.Name;
      }
    },
    SET_CONFIG_CUSTOM_CERT: (state, action: PayloadAction<string>) => {
      state.config.CustomCert = action.payload;
    },
    SET_CONFIG_CERTIFICATE: (state, action: PayloadAction<string>) => {
      const cert = state.data.Certificates.find(cert => String(cert.Id) === action.payload);
      if (cert) {
        state.config.CertificateId = cert.Id;
        state.config.CertificateName = cert.Name;
      }
    },
    SET_SERVICE_NAME: (state, action: PayloadAction<string>) => {
      state.service.Name = action.payload;
    },
    SET_SERVICE_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.service.Description = action.payload;
    },
    SET_SERVICE_URL: (state, action: PayloadAction<string>) => {
      state.service.Url = action.payload;
    },
    SET_SERVICE_CLOUD: (state, action: PayloadAction<boolean>) => {
      state.service.IsCloud = action.payload;
    },
    SET_TYPE_NAME: (state, action: PayloadAction<string>) => {
      state.type.Name = action.payload;
    },
    SET_TYPE_DESCRIPTION: (state, action: PayloadAction<string>) => {
      state.type.Description = action.payload;
    },
    SET_TYPE_HOSTED_ON: (state, action: PayloadAction<string>) => {
      state.type.HostedOn = action.payload;
    },
    SET_TYPE_SERVICE: (state, action: PayloadAction<string>) => {
      const service = state.data.Services.find(service => String(service.Id) === action.payload);
      if (service) {
        state.type.ServiceId = service.Id;
        state.type.ServiceName = service.Name;
      }
    },
    SET_TYPE_FILE_DIFFERENCE: (state, action: PayloadAction<boolean>) => {
      state.type.FileDifference = action.payload;
    },
    SHOW_SIGNING_PIPELINE_MODAL: (state, action: PayloadAction<SigningConfig>) => {
      state.filePaths = ['folder/*.xml'];
      state.copyModal = action.payload;
    },
    ADD_SIGNING_PIPELINE_PATH: state => {
      state.filePaths.push('');
    },
    SET_SIGNING_PIPELINE_PATH: (state, action: PayloadAction<KeyValuePair<number, string>>) => {
      state.filePaths[action.payload.Key] = action.payload.Value;
    },
    UPDATE_SIGNING_PIPELINE_CODE: state => {
      if (state.copyModal) {
        const files = state.filePaths
          .filter(Boolean)
          .map(f => `'${f.replace(/\\/g, '\\\\').replace(/\'/g, "\\'")}'`)
          .join(', ');
        if (state.copyModal.CustomCert) {
          state.code = `signing(
  type: '${state.copyModal.TypeName}',
  configuration: '${state.copyModal.Name}',
  customCert: '${state.copyModal.CustomCert}',
  files: [${files}],
)`;
        } else {
          state.code = `signing(
  type: '${state.copyModal.TypeName}',
  configuration: '${state.copyModal.Name}',
  files: [${files}],
)`;
        }
      }
    },
  },
  extraReducers: builder => {
    builder.addCase(HIDE_MODAL, state => {
      state.certificateOperation = undefined;
      state.configOperation = undefined;
      state.serviceOperation = undefined;
      state.typeOperation = undefined;
      state.copyModal = undefined;
    });
  },
});

export const {
  SET_SIGNING_SCREEN,
  FETCH_SIGNING_DATA,
  FETCH_SIGNING_DATA_FULFILLED,
  FETCH_SIGNING_DATA_REJECTED,
  SHOW_EDIT_SIGNING_CERT_MODAL,
  SHOW_EDIT_SIGNING_CONFIG_MODAL,
  SHOW_EDIT_SIGNING_SERVICE_MODAL,
  SHOW_EDIT_SIGNING_TYPE_MODAL,
  CREATE_CERTIFICATE,
  CREATE_CERTIFICATE_FULFILLED,
  CREATE_CERTIFICATE_REJECTED,
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
  CREATE_TYPE,
  CREATE_TYPE_FULFILLED,
  CREATE_TYPE_REJECTED,
  UPDATE_TYPE,
  UPDATE_TYPE_FULFILLED,
  UPDATE_TYPE_REJECTED,
  DELETE_TYPE,
  DELETE_TYPE_FULFILLED,
  DELETE_TYPE_REJECTED,
  SET_CERTIFICATE_NAME,
  SET_CERTIFICATE_DESCRIPTION,
  SET_CERTIFICATE_HASH,
  SET_CERTIFICATE_EXPIRATION_DATE,
  SET_CERTIFICATE_SELF_SIGNED,
  SET_CERTIFICATE_PUBLIC_CERT,
  SET_CERTIFICATE_KEY_CONTAINER,
  SET_CERTIFICATE_DESCRIPTION_URL,
  SET_CONFIG_NAME,
  SET_CONFIG_TYPE,
  SET_CONFIG_CUSTOM_CERT,
  SET_CONFIG_CERTIFICATE,
  SET_SERVICE_NAME,
  SET_SERVICE_DESCRIPTION,
  SET_SERVICE_URL,
  SET_SERVICE_CLOUD,
  SET_TYPE_NAME,
  SET_TYPE_DESCRIPTION,
  SET_TYPE_HOSTED_ON,
  SET_TYPE_SERVICE,
  SET_TYPE_FILE_DIFFERENCE,
  SHOW_SIGNING_PIPELINE_MODAL,
  ADD_SIGNING_PIPELINE_PATH,
  SET_SIGNING_PIPELINE_PATH,
  UPDATE_SIGNING_PIPELINE_CODE,
} = slice.actions;

export default slice.reducer;

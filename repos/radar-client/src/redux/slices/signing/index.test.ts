import { describe, expect, it } from 'vitest';
import {
  initialState,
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
  CREATE_CONFIG,
  CREATE_CONFIG_FULFILLED,
  CREATE_CONFIG_REJECTED,
  CREATE_SERVICE,
  CREATE_SERVICE_FULFILLED,
  CREATE_SERVICE_REJECTED,
  CREATE_TYPE,
  CREATE_TYPE_FULFILLED,
  CREATE_TYPE_REJECTED,
  DELETE_CERTIFICATE,
  DELETE_CERTIFICATE_FULFILLED,
  DELETE_CERTIFICATE_REJECTED,
  DELETE_CONFIG,
  DELETE_CONFIG_FULFILLED,
  DELETE_CONFIG_REJECTED,
  DELETE_SERVICE,
  DELETE_SERVICE_FULFILLED,
  DELETE_SERVICE_REJECTED,
  DELETE_TYPE,
  DELETE_TYPE_FULFILLED,
  DELETE_TYPE_REJECTED,
  UPDATE_CERTIFICATE,
  UPDATE_CERTIFICATE_FULFILLED,
  UPDATE_CERTIFICATE_REJECTED,
  UPDATE_CONFIG,
  UPDATE_CONFIG_FULFILLED,
  UPDATE_CONFIG_REJECTED,
  UPDATE_SERVICE,
  UPDATE_SERVICE_FULFILLED,
  UPDATE_SERVICE_REJECTED,
  UPDATE_TYPE,
  UPDATE_TYPE_FULFILLED,
  UPDATE_TYPE_REJECTED,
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
  SET_TYPE_NAME,
  SET_TYPE_DESCRIPTION,
  SET_TYPE_HOSTED_ON,
  SET_TYPE_FILE_DIFFERENCE,
  SET_TYPE_SERVICE,
  SHOW_SIGNING_PIPELINE_MODAL,
  ADD_SIGNING_PIPELINE_PATH,
  SET_SIGNING_PIPELINE_PATH,
  UPDATE_SIGNING_PIPELINE_CODE,
  SET_SERVICE_CLOUD,
} from '.';
import reducer from '.';
import {
  SigningCertificate,
  SigningConfig,
  SigningData,
  SigningService,
  SigningType,
} from './types';
import { HIDE_MODAL } from '../modals';

describe('Redux scripts reducer', () => {
  const certificate: SigningCertificate = {
    Id: 1,
    Name: 'Name',
    PublicCert: 'PublicCert',
    KeyContainer: 'KeyContainer',
    Hash: 'Hash',
    Description: 'Description',
    DescriptionUrl: 'DescriptionUrl',
    ExpirationDate: 'ExpirationDate',
    SelfSigned: false,
  };
  const certificate2: SigningCertificate = {
    ...certificate,
    Id: 101,
  };
  const certificate3: SigningCertificate = {
    ...certificate,
    Id: 101,
    Name: 'UPDATED',
  };
  const config: SigningConfig = {
    Id: 2,
    Name: 'Name',
    CustomCert: 'CustomCert',
    CertificateName: 'CertificateName',
    CertificateId: 1,
    TypeName: 'TypeName',
    TypeId: 4,
  };
  const config2: SigningConfig = {
    ...config,
    Id: 102,
    TypeId: 104,
  };
  const config3: SigningConfig = {
    ...config,
    Id: 102,
    TypeId: 104,
    Name: 'UPDATED',
  };
  const service: SigningService = {
    Id: 3,
    Name: 'Name',
    Url: 'Url',
    Description: 'Description',
    IsCloud: true,
  };
  const service2: SigningService = {
    ...service,
    Id: 103,
  };
  const service3: SigningService = {
    ...service,
    Id: 103,
    Name: 'UPDATED',
  };
  const type: SigningType = {
    Id: 4,
    Name: 'Name',
    Description: 'Description',
    HostedOn: 'HostedOn',
    FileDifference: true,
    ServiceName: 'ServiceName',
    ServiceId: 3,
  };
  const type2: SigningType = {
    ...type,
    Id: 104,
    ServiceId: 103,
  };
  const type3: SigningType = {
    ...type,
    Id: 104,
    ServiceId: 103,
    Name: 'UPDATED',
  };
  const data: SigningData = {
    Certificates: [certificate],
    Configs: [config],
    Services: [service],
    Types: [type],
  };

  it('should return the initial state', () => {
    expect(reducer(undefined, { type: 'EMPTY' })).toEqual(initialState);
  });

  it('should handle SET_SIGNING_SCREEN', () => {
    expect(reducer(initialState, SET_SIGNING_SCREEN('types'))).toEqual({
      ...initialState,
      screen: 'types',
    });
  });

  it('should handle FETCH_SIGNING_DATA', () => {
    expect(reducer(initialState, FETCH_SIGNING_DATA())).toEqual({
      ...initialState,
      fetching: true,
    });
  });
  it('should handle FETCH_SIGNING_DATA_FULFILLED', () => {
    expect(
      reducer({ ...initialState, fetching: true }, FETCH_SIGNING_DATA_FULFILLED(data)),
    ).toEqual({
      ...initialState,
      data,
    });
  });
  it('should handle FETCH_SIGNING_DATA_REJECTED', () => {
    expect(
      reducer({ ...initialState, fetching: true }, FETCH_SIGNING_DATA_REJECTED('ERROR')),
    ).toEqual({
      ...initialState,
      error: 'ERROR',
    });
  });

  it('should handle SHOW_EDIT_SIGNING_CERT_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_SIGNING_CERT_MODAL())).toEqual({
      ...initialState,
      certificateOperation: 'create',
    });
  });
  it('should handle SHOW_EDIT_SIGNING_CERT_MODAL for edit', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Certificates: [certificate, certificate2, certificate3],
          },
        },
        SHOW_EDIT_SIGNING_CERT_MODAL(1),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Certificates: [certificate, certificate2, certificate3],
      },
      certificateOperation: 'edit',
      certificate,
    });
  });

  it('should handle SHOW_EDIT_SIGNING_CONFIG_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_SIGNING_CONFIG_MODAL())).toEqual({
      ...initialState,
      configOperation: 'create',
    });
  });
  it('should handle SHOW_EDIT_SIGNING_CONFIG_MODAL for edit', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Configs: [config, config2, config3],
          },
        },
        SHOW_EDIT_SIGNING_CONFIG_MODAL(2),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Configs: [config, config2, config3],
      },
      configOperation: 'edit',
      config,
    });
  });

  it('should handle SHOW_EDIT_SIGNING_SERVICE_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_SIGNING_SERVICE_MODAL())).toEqual({
      ...initialState,
      serviceOperation: 'create',
    });
  });
  it('should handle SHOW_EDIT_SIGNING_SERVICE_MODAL for edit', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Services: [service, service2, service3],
          },
        },
        SHOW_EDIT_SIGNING_SERVICE_MODAL(3),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Services: [service, service2, service3],
      },
      serviceOperation: 'edit',
      service,
    });
  });

  it('should handle SHOW_EDIT_SIGNING_TYPE_MODAL for create', () => {
    expect(reducer(initialState, SHOW_EDIT_SIGNING_TYPE_MODAL())).toEqual({
      ...initialState,
      typeOperation: 'create',
    });
  });
  it('should handle SHOW_EDIT_SIGNING_TYPE_MODAL for edit', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Types: [type, type2, type3],
          },
        },
        SHOW_EDIT_SIGNING_TYPE_MODAL(4),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Types: [type, type2, type3],
      },
      typeOperation: 'edit',
      type,
    });
  });

  it('should handle CREATE_CERTIFICATE', () => {
    expect(reducer(initialState, CREATE_CERTIFICATE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle CREATE_CERTIFICATE_FULFILLED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_CERTIFICATE_FULFILLED(certificate)),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Certificates: [certificate],
      },
    });
  });
  it('should handle CREATE_CERTIFICATE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, CREATE_CERTIFICATE_REJECTED('ERROR')),
    ).toEqual(initialState);
  });

  it('should handle CREATE_CONFIG', () => {
    expect(reducer(initialState, CREATE_CONFIG())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle CREATE_CONFIG_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_CONFIG_FULFILLED(config))).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Configs: [config],
      },
    });
  });
  it('should handle CREATE_CONFIG_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_CONFIG_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle CREATE_SERVICE', () => {
    expect(reducer(initialState, CREATE_SERVICE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle CREATE_SERVICE_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_SERVICE_FULFILLED(service))).toEqual(
      {
        ...initialState,
        data: {
          ...initialState.data,
          Services: [service],
        },
      },
    );
  });
  it('should handle CREATE_SERVICE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_SERVICE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle CREATE_TYPE', () => {
    expect(reducer(initialState, CREATE_TYPE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle CREATE_TYPE_FULFILLED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_TYPE_FULFILLED(type))).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Types: [type],
      },
    });
  });
  it('should handle CREATE_TYPE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, CREATE_TYPE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle DELETE_CERTIFICATE', () => {
    expect(reducer(initialState, DELETE_CERTIFICATE(certificate))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle DELETE_CERTIFICATE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Certificates: [certificate, certificate2],
          },
        },
        DELETE_CERTIFICATE_FULFILLED(certificate),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Certificates: [certificate2],
      },
    });
  });
  it('should handle DELETE_CERTIFICATE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, DELETE_CERTIFICATE_REJECTED('ERROR')),
    ).toEqual(initialState);
  });

  it('should handle DELETE_CONFIG', () => {
    expect(reducer(initialState, DELETE_CONFIG(config))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle DELETE_CONFIG_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Configs: [config, config2],
          },
        },
        DELETE_CONFIG_FULFILLED(config),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Configs: [config2],
      },
    });
  });
  it('should handle DELETE_CONFIG_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, DELETE_CONFIG_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle DELETE_SERVICE', () => {
    expect(reducer(initialState, DELETE_SERVICE(service))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle DELETE_SERVICE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Services: [service, service2],
          },
        },
        DELETE_SERVICE_FULFILLED(service),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Services: [service2],
      },
    });
  });
  it('should handle DELETE_SERVICE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, DELETE_SERVICE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle DELETE_TYPE', () => {
    expect(reducer(initialState, DELETE_TYPE(type))).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle DELETE_TYPE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Types: [type, type2],
          },
        },
        DELETE_TYPE_FULFILLED(type),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Types: [type2],
      },
    });
  });
  it('should handle DELETE_TYPE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, DELETE_TYPE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle UPDATE_CERTIFICATE', () => {
    expect(reducer(initialState, UPDATE_CERTIFICATE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle UPDATE_CERTIFICATE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Certificates: [certificate, certificate2],
          },
        },
        UPDATE_CERTIFICATE_FULFILLED(certificate3),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Certificates: [certificate, certificate3],
      },
    });
  });
  it('should handle UPDATE_CERTIFICATE_REJECTED', () => {
    expect(
      reducer({ ...initialState, managing: true }, UPDATE_CERTIFICATE_REJECTED('ERROR')),
    ).toEqual(initialState);
  });

  it('should handle UPDATE_CONFIG', () => {
    expect(reducer(initialState, UPDATE_CONFIG())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle UPDATE_CONFIG_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Configs: [config, config2],
          },
        },
        UPDATE_CONFIG_FULFILLED(config3),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Configs: [config, config3],
      },
    });
  });
  it('should handle UPDATE_CONFIG_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_CONFIG_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle UPDATE_SERVICE', () => {
    expect(reducer(initialState, UPDATE_SERVICE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle UPDATE_SERVICE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Services: [service, service2],
          },
        },
        UPDATE_SERVICE_FULFILLED(service3),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Services: [service, service3],
      },
    });
  });
  it('should handle UPDATE_SERVICE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_SERVICE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle UPDATE_TYPE', () => {
    expect(reducer(initialState, UPDATE_TYPE())).toEqual({
      ...initialState,
      managing: true,
    });
  });
  it('should handle UPDATE_TYPE_FULFILLED', () => {
    expect(
      reducer(
        {
          ...initialState,
          managing: true,
          data: {
            ...initialState.data,
            Types: [type, type2],
          },
        },
        UPDATE_TYPE_FULFILLED(type3),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Types: [type, type3],
      },
    });
  });
  it('should handle UPDATE_TYPE_REJECTED', () => {
    expect(reducer({ ...initialState, managing: true }, UPDATE_TYPE_REJECTED('ERROR'))).toEqual(
      initialState,
    );
  });

  it('should handle SET_CERTIFICATE_NAME', () => {
    expect(reducer(initialState, SET_CERTIFICATE_NAME('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        Name: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_DESCRIPTION', () => {
    expect(reducer(initialState, SET_CERTIFICATE_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        Description: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_HASH', () => {
    expect(reducer(initialState, SET_CERTIFICATE_HASH('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        Hash: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_EXPIRATION_DATE', () => {
    expect(reducer(initialState, SET_CERTIFICATE_EXPIRATION_DATE('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        ExpirationDate: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_SELF_SIGNED', () => {
    expect(reducer(initialState, SET_CERTIFICATE_SELF_SIGNED(true))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        SelfSigned: true,
      },
    });
  });
  it('should handle SET_CERTIFICATE_PUBLIC_CERT', () => {
    expect(reducer(initialState, SET_CERTIFICATE_PUBLIC_CERT('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        PublicCert: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_KEY_CONTAINER', () => {
    expect(reducer(initialState, SET_CERTIFICATE_KEY_CONTAINER('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        KeyContainer: 'DUMMY',
      },
    });
  });
  it('should handle SET_CERTIFICATE_DESCRIPTION_URL', () => {
    expect(reducer(initialState, SET_CERTIFICATE_DESCRIPTION_URL('DUMMY'))).toEqual({
      ...initialState,
      certificate: {
        ...initialState.certificate,
        DescriptionUrl: 'DUMMY',
      },
    });
  });

  it('should handle SET_CONFIG_NAME', () => {
    expect(reducer(initialState, SET_CONFIG_NAME('DUMMY'))).toEqual({
      ...initialState,
      config: {
        ...initialState.config,
        Name: 'DUMMY',
      },
    });
  });
  it('should handle SET_CONFIG_TYPE', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Types: [type],
          },
        },
        SET_CONFIG_TYPE('4'),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Types: [type],
      },
      config: {
        ...initialState.config,
        TypeId: 4,
        TypeName: 'Name',
      },
    });
  });
  it('should handle SET_CONFIG_CUSTOM_CERT', () => {
    expect(reducer(initialState, SET_CONFIG_CUSTOM_CERT('DUMMY'))).toEqual({
      ...initialState,
      config: {
        ...initialState.config,
        CustomCert: 'DUMMY',
      },
    });
  });
  it('should handle SET_CONFIG_CERTIFICATE', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Certificates: [certificate],
          },
        },
        SET_CONFIG_CERTIFICATE('1'),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Certificates: [certificate],
      },
      config: {
        ...initialState.config,
        CertificateId: 1,
        CertificateName: 'Name',
      },
    });
  });

  it('should handle SET_SERVICE_NAME', () => {
    expect(reducer(initialState, SET_SERVICE_NAME('DUMMY'))).toEqual({
      ...initialState,
      service: {
        ...initialState.service,
        Name: 'DUMMY',
      },
    });
  });
  it('should handle SET_SERVICE_DESCRIPTION', () => {
    expect(reducer(initialState, SET_SERVICE_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      service: {
        ...initialState.service,
        Description: 'DUMMY',
      },
    });
  });
  it('should handle SET_SERVICE_URL', () => {
    expect(reducer(initialState, SET_SERVICE_URL('DUMMY'))).toEqual({
      ...initialState,
      service: {
        ...initialState.service,
        Url: 'DUMMY',
      },
    });
  });
  it('should handle SET_SERVICE_CLOUD', () => {
    expect(reducer(initialState, SET_SERVICE_CLOUD(false))).toEqual({
      ...initialState,
      service: {
        ...initialState.service,
        IsCloud: false,
      },
    });
  });

  it('should handle SET_TYPE_NAME', () => {
    expect(reducer(initialState, SET_TYPE_NAME('DUMMY'))).toEqual({
      ...initialState,
      type: {
        ...initialState.type,
        Name: 'DUMMY',
      },
    });
  });
  it('should handle SET_TYPE_DESCRIPTION', () => {
    expect(reducer(initialState, SET_TYPE_DESCRIPTION('DUMMY'))).toEqual({
      ...initialState,
      type: {
        ...initialState.type,
        Description: 'DUMMY',
      },
    });
  });
  it('should handle SET_TYPE_HOSTED_ON', () => {
    expect(reducer(initialState, SET_TYPE_HOSTED_ON('DUMMY'))).toEqual({
      ...initialState,
      type: {
        ...initialState.type,
        HostedOn: 'DUMMY',
      },
    });
  });
  it('should handle SET_TYPE_SERVICE', () => {
    expect(
      reducer(
        {
          ...initialState,
          data: {
            ...initialState.data,
            Services: [service],
          },
        },
        SET_TYPE_SERVICE('3'),
      ),
    ).toEqual({
      ...initialState,
      data: {
        ...initialState.data,
        Services: [service],
      },
      type: {
        ...initialState.type,
        ServiceId: 3,
        ServiceName: 'Name',
      },
    });
  });
  it('should handle SET_TYPE_FILE_DIFFERENCE', () => {
    expect(reducer(initialState, SET_TYPE_FILE_DIFFERENCE(true))).toEqual({
      ...initialState,
      type: {
        ...initialState.type,
        FileDifference: true,
      },
    });
  });
  it('should handle SHOW_SIGNING_PIPELINE_MODAL', () => {
    expect(reducer(initialState, SHOW_SIGNING_PIPELINE_MODAL(config))).toEqual({
      ...initialState,
      copyModal: config,
      filePaths: ['folder/*.xml'],
    });
  });
  it('should handle ADD_SIGNING_PIPELINE_PATH', () => {
    expect(reducer(initialState, ADD_SIGNING_PIPELINE_PATH())).toEqual({
      ...initialState,
      filePaths: [...initialState.filePaths, ''],
    });
  });
  it('should handle SET_SIGNING_PIPELINE_PATH', () => {
    expect(
      reducer(initialState, SET_SIGNING_PIPELINE_PATH({ Key: 0, Value: 'test path' })),
    ).toEqual({
      ...initialState,
      filePaths: ['test path'],
    });
  });
  it('should handle UPDATE_SIGNING_PIPELINE_CODE', () => {
    expect(
      reducer(
        { ...initialState, copyModal: config, filePaths: ['a', 'b'] },
        UPDATE_SIGNING_PIPELINE_CODE(),
      ),
    ).toEqual({
      ...initialState,
      copyModal: config,
      filePaths: ['a', 'b'],
      code: `signing(
  type: 'TypeName',
  configuration: 'Name',
  customCert: 'CustomCert',
  files: ['a', 'b'],
)`,
    });
  });

  it('extra HIDE_MODAL', () => {
    expect(
      reducer(
        {
          ...initialState,
          certificateOperation: 'create',
          configOperation: 'create',
          serviceOperation: 'create',
          typeOperation: 'create',
          copyModal: config,
        },
        HIDE_MODAL(),
      ),
    ).toEqual(initialState);
  });
});

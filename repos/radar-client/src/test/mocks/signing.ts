import {
  SigningCertificate,
  SigningConfig,
  SigningData,
  SigningService,
  SigningType,
} from '../../redux/slices/signing/types';

export const mock_certificates: SigningCertificate[] = [
  {
    Id: 1,
    Name: 'CertName1',
    PublicCert: 'PublicCert1',
    KeyContainer: 'KeyContainer1',
    Hash: 'Hash1',
    Description: 'Description1',
    DescriptionUrl: 'DescriptionUrl1',
    ExpirationDate: '3000-01-01',
    SelfSigned: false,
  },
  {
    Id: 2,
    Name: 'CertName2',
    PublicCert: 'PublicCert2',
    KeyContainer: 'KeyContainer2',
    Hash: 'Hash2',
    Description: 'Description2',
    DescriptionUrl: 'DescriptionUrl2',
    ExpirationDate: '2000-01-01',
    SelfSigned: true,
  },
];

export const mock_configs: SigningConfig[] = [
  {
    Id: 3,
    Name: 'ConfigName1',
    CustomCert: 'CustomCert1',
    CertificateName: 'CertName1',
    CertificateId: 1,
    TypeName: 'TypeName1',
    TypeId: 9,
  },
  {
    Id: 4,
    Name: 'ConfigName2',
    CustomCert: 'CustomCert2',
    CertificateName: 'CertName2',
    CertificateId: 2,
    TypeName: 'TypeName2',
    TypeId: 10,
  },
];

export const mock_services: SigningService[] = [
  {
    Id: 7,
    Name: 'ServiceName1',
    Url: 'Url1',
    Description: 'Description1',
    IsCloud: true,
  },
  {
    Id: 8,
    Name: 'ServiceName2',
    Url: 'Url2',
    Description: 'Description2',
    IsCloud: false,
  },
];

export const mock_types: SigningType[] = [
  {
    Id: 9,
    Name: 'TypeName1',
    Description: 'Description1',
    HostedOn: 'windows',
    FileDifference: true,
    ServiceName: 'ServiceName1',
    ServiceId: 7,
  },
  {
    Id: 10,
    Name: 'TypeName2',
    Description: 'Description2',
    HostedOn: 'linux',
    FileDifference: true,
    ServiceName: 'ServiceName2',
    ServiceId: 8,
  },
];

export const mock_signing_data: SigningData = {
  Certificates: mock_certificates,
  Configs: mock_configs,
  Services: mock_services,
  Types: mock_types,
};

export const mock_signing_no_data: SigningData = {
  Certificates: [],
  Configs: [],
  Services: [],
  Types: [],
};

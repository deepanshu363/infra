export type SigningScreen = 'configs' | 'types' | 'certs' | 'services';

export type SigningState = {
  screen: SigningScreen;
  managing: boolean;
  fetching: boolean;
  data: SigningData;
  error: string;
  certificate: SigningCertificate;
  certificateOperation?: 'create' | 'edit';
  config: SigningConfig;
  configOperation?: 'create' | 'edit';
  service: SigningService;
  serviceOperation?: 'create' | 'edit';
  type: SigningType;
  typeOperation?: 'create' | 'edit';
  copyModal?: SigningConfig;
  filePaths: string[];
  code: string;
};

export type SigningData = {
  Certificates: SigningCertificate[];
  Configs: SigningConfig[];
  Services: SigningService[];
  Types: SigningType[];
};

export type SigningCertificate = {
  Id: number;
  Name: string;
  PublicCert: string;
  KeyContainer: string;
  Hash: string;
  Description: string;
  DescriptionUrl: string;
  ExpirationDate: string;
  SelfSigned: boolean;
};

export type SigningConfig = {
  Id: number;
  Name: string;
  CustomCert: string;
  CertificateName: string;
  CertificateId: number;
  TypeName: string;
  TypeId: number;
};

export type SigningService = {
  Id: number;
  Name: string;
  Url: string;
  Description: string;
  IsCloud: boolean;
};

export type SigningType = {
  Id: number;
  Name: string;
  Description: string;
  HostedOn: string;
  FileDifference: boolean;
  ServiceName: string;
  ServiceId: number;
};

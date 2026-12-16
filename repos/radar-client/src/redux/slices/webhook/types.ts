import { Parameter } from '../jobs/types';

export type WebhookState = {
  id: number;
  branch: string;
  url: string;
  parameters: Parameter[];
};

export type ReplaceParameterPayload = {
  parameter: Parameter;
  name: string;
};

export type UpdateParameterPayload = {
  name: string;
  value: string;
};

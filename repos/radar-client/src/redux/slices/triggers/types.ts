import { KeyValuePair } from '../../../types/kvp';

export type TriggersState = {
  productId: number;
  trigger: Trigger;
  managing: boolean;
  triggers: Trigger[];
  configs: string[];
  fetchingTriggers: boolean;
  fetchingTriggersError: string;
  parsedParameters: KeyValuePair<string, ParsedTriggerParameter[]>[];
};

export type Trigger = {
  Id: number;
  Name: string;
  SourceProductId: number;
  SourceProductName: string;
  SourceConfigId: number;
  SourceConfigName: string;
  SourceComponentId: number;
  SourceComponentName: string;
  SourceMilestoneId: number;
  SourceMilestoneName: string;
  TargetConfigId: number;
  TargetConfigName: string;
  TargetJobId: number;
  TargetJobName: string;
  TargetBranch?: string;
  Parameters: KeyValuePair[];
};

export type TriggersResponsePayload = {
  Triggers: Trigger[];
  Configs: string[];
};

export type ParsedTriggerParameter = {
  type: 'literal' | 'configured';
  value: string;
};

import { TriggersResponsePayload } from '../../redux/slices/triggers/types';

export const mock_triggers: TriggersResponsePayload = {
  Triggers: [
    {
      Id: 1,
      Name: 'test trigger 1',
      SourceProductId: 1,
      SourceProductName: 'test product 1',
      SourceConfigId: 1,
      SourceConfigName: 'test component 1',
      SourceComponentId: 1,
      SourceComponentName: 'test 1.0.0',
      SourceMilestoneId: 1,
      SourceMilestoneName: 'test milestone 1',
      TargetConfigId: 1,
      TargetConfigName: 'test component 1',
      TargetJobId: 1,
      TargetJobName: 'test job 1',
      TargetBranch: 'master',
      Parameters: [],
    },
    {
      Id: 2,
      Name: 'test trigger 2',
      SourceProductId: 2,
      SourceProductName: 'test product 2',
      SourceConfigId: 2,
      SourceConfigName: 'test component 2',
      SourceComponentId: 2,
      SourceComponentName: 'test 2.0.0',
      SourceMilestoneId: 2,
      SourceMilestoneName: 'test milestone 2',
      TargetConfigId: 4,
      TargetConfigName: 'test component 4',
      TargetJobId: 4,
      TargetJobName: 'test job 4',
      TargetBranch: 'master',
      Parameters: [
        {
          Key: 'test parameter name 1',
          Value: 'test value 1',
        },
        {
          Key: 'test parameter name 2',
          Value: 'test value 2',
        },
        {
          Key: 'test parameter name 3',
          Value: 'test value 3',
        },
      ],
    },
  ],
  Configs: ['PRODUCT', 'COMPONENT', 'VERSION'],
};

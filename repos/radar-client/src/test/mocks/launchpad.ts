import { GithubInstance } from '../../redux/slices/jobs/types';
import { Milestone } from '../../redux/slices/launchpad/types';

export const mock_milestones: Milestone[] = [
  {
    Active: 1,
    BuildMileStoneId: 1,
    BuildMileStoneLevel: 1,
    BuildMilestoneName: 'test milestone 1',
    PromotionState: 1,
  },
  {
    Active: 1,
    BuildMileStoneId: 2,
    BuildMileStoneLevel: 2,
    BuildMilestoneName: 'test milestone 2',
    PromotionState: 2,
  },
];

export const mock_github_instances: GithubInstance[] = [
  {
    Id: 1,
    Domain: 'trellix.github.com',
    Name: 'test github instance 1',
    SshCredentialId: 'test ssh credential id 1',
    TokenCredentialId: 'test token credential id 1',
  },
  {
    Id: 2,
    Domain: 'github.trellix.com',
    Name: 'test github instance 2',
    SshCredentialId: 'test ssh credential id 2',
    TokenCredentialId: 'test token credential id 2',
  },
];

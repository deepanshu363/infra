import { Notification } from '../../redux/slices/notifications/types';

export const mock_notifications: Notification[] = [
  {
    Id: 123,
    Name: 'Test notification name 1',
    Description: 'Test notification description 1',
    Email: 'test.user@trellix.com',
  },
  {
    Id: 234,
    Name: 'Test notification name 2',
    Description: 'Test notification description 2',
    Email: null,
  },
  {
    Id: 345,
    Name: 'Test notification name 3',
    Description: 'Test notification description 3',
    Email:
      'test.user.1@trellix.com, test.user.2@trellix.com, test.user.3@trellix.com, test.user.4@trellix.com, test.user.5@trellix.com, test.user.6@trellix.com, test.user.7@trellix.com, test.user.8@trellix.com, test.user.9@trellix.com, test.user.10@trellix.com, padding',
  },
];

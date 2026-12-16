import { epicTester } from '../../../test/epicTester';
import { TOAST, TOAST_ERROR, TOAST_INFO, TOAST_SUCCESS } from '../../slices/toast';
import { mapToastEpics } from './mapToastEpics';
import { vi } from 'vitest';

vi.mock('../../../utilities/id', () => ({ id: () => 123 }));

const [info, success, error] = mapToastEpics;

epicTester({ info }, [
  {
    name: `TOAST_INFO to TOAST`,
    hot: ['a', { a: TOAST_INFO({ title: 'test title', subtitle: 'test subtitle' }) }],
    output: [
      'a',
      {
        a: TOAST({
          duration: 5000,
          id: 123,
          style: 'info',
          title: 'test title',
          subtitle: 'test subtitle',
        }),
      },
    ],
  },
]);

epicTester({ success }, [
  {
    name: `TOAST_SUCCESS to TOAST`,
    hot: ['a', { a: TOAST_SUCCESS({ title: 'test title', subtitle: 'test subtitle' }) }],
    output: [
      'a',
      {
        a: TOAST({
          duration: 5000,
          id: 123,
          style: 'success',
          title: 'test title',
          subtitle: 'test subtitle',
        }),
      },
    ],
  },
]);

epicTester({ error }, [
  {
    name: `TOAST_ERROR to TOAST`,
    hot: ['a', { a: TOAST_ERROR({ title: 'test title', subtitle: 'test subtitle' }) }],
    output: [
      'a',
      {
        a: TOAST({
          duration: null,
          id: 123,
          style: 'danger',
          title: 'test title',
          subtitle: 'test subtitle',
        }),
      },
    ],
  },
]);

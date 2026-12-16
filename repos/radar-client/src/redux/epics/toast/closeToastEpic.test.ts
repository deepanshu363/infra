import { CLOSE_TOAST, TOAST } from '../../slices/toast';
import { closeToastEpic } from './closeToastEpic';
import { epicTester } from '../../../test/epicTester';

epicTester({ closeToastEpic }, [
  {
    name: `TOAST to CLOSE_TOAST`,
    hot: [
      'a',
      {
        a: TOAST({
          id: 123,
          duration: 10,
          style: 'info',
          title: 'test title',
          subtitle: 'test subtitle',
        }),
      },
    ],
    output: [
      '----------a',
      {
        a: CLOSE_TOAST(123),
      },
    ],
  },
  {
    name: `TOAST will not close if duration is null`,
    hot: [
      'a',
      {
        a: TOAST({
          id: 123,
          duration: null,
          style: 'info',
          title: 'test title',
          subtitle: 'test subtitle',
        }),
      },
    ],
    output: ['', {}],
  },
]);

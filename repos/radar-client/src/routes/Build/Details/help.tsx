import { HelpTable } from '../Common/HelpTable';

export const help = {
  av: (
    <p>
      The antivirus scan is executed as a downstream process after the build is successfully
      completed. Some milestone promotions are unavailable until the scan has successfully
      completed.
    </p>
  ),
  avStatus: (
    <HelpTable>
      {[
        { Key: 'N/A', Value: 'The scan has not been performed' },
        { Key: 'In Progress', Value: 'The scan is in progress' },
        { Key: 'Successful', Value: 'The scan was successful' },
        { Key: 'Failed', Value: 'The scan failed' },
        { Key: 'Positive', Value: 'The scan found one or more threats' },
      ]}
    </HelpTable>
  ),
  avError: <p>The error that occurred while performing the antivirus scan.</p>,
  avDat: <p>The version of the DAT file used for the scan.</p>,
};

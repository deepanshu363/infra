/**
 * Help content shown in the target job section of the edit trigger form
 */
export const JobHelp = () => (
  <div>
    <p>
      <strong>Triggered Job</strong>
    </p>
    <p>
      This is the downstream job for which a build will be kicked-off when the build milestone above
      is reached.
    </p>
    <p>All other fields are mandatory.</p>
  </div>
);

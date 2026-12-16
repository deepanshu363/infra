import { HelpTable } from '../../Common/HelpTable';

export const help = {
  system: (
    <div>
      <p>Name of the system that produced this build.</p>
      <p>
        Usually this is <code>Orbit</code>, but Radar can also injest build from other systems.
      </p>
    </div>
  ),
  buildType: (
    <HelpTable>
      {[
        { Key: 'Default', Value: "Default build type. Can't be re-packaged." },
        { Key: 'Build', Value: 'Build only. Can be re-packaged.' },
        { Key: 'Package', Value: 'Package only. Re-packages another build.' },
        {
          Key: 'BuildAndPackage',
          Value: (
            <>
              Provides a single <code>Build</code> and <code>Package</code> type. Can be
              re-packaged.
            </>
          ),
        },
      ]}
    </HelpTable>
  ),
  packageType: (
    <div>
      <p>
        The value of the <code>packageType</code> environment variable at the start of the build.
        Can be used to describe the package.
      </p>
      <p>
        E.g.: <code>L10N Package</code>, <code>WHQL Signed</code>
      </p>
    </div>
  ),
  pipelineCommon: (
    <div>
      Version of the <code>pipeline-common</code> shared library used in this build
    </div>
  ),
  whitelisting: (
    <div>
      <p>
        Whitelisting is automatically triggered when a build reaches the milestone configured for
        the product in Launchpad.
      </p>
      <HelpTable>
        {[
          { Key: 'N/A', Value: 'Whitelisting has not been performed' },
          { Key: 'Submitted', Value: 'Files have been sent to the whitelisting team' },
          { Key: 'Received', Value: 'Files have been received by the whitelisting team' },
          { Key: 'Successful', Value: 'Whitelisting has completed successfully' },
          { Key: 'Failed', Value: 'Whitelisting has failed' },
        ]}
      </HelpTable>
    </div>
  ),
  comment: (
    <div>
      The value of the <code>KickOffComment</code> environment variable at the start of the build.
    </div>
  ),
};

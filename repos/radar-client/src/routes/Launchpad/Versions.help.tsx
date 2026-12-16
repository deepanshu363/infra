export const help = {
  main: (
    <div>
      <p>
        <strong>Enable Or Disable a Version</strong>
      </p>
      <p>
        To edit, select the Product, Component, Version &amp; select the relevant Active setting
      </p>
      <p>An inactive Version will not be displayed in Radar</p>
    </div>
  ),
  products: (
    <div>
      <p>
        <strong>Product</strong>
      </p>
      <p>The Product that the Version belongs to</p>
    </div>
  ),
  components: (
    <div>
      <p>
        <strong>Component</strong>
      </p>
      <p>The Component that the Version belongs to</p>
    </div>
  ),
  versions: (
    <div>
      <p>
        <strong>Version</strong>
      </p>
      <p>The Version you wish to enable/disable</p>
    </div>
  ),
  nextBuildNumber: (
    <div>
      <p>
        <strong>Next Build Number</strong>
      </p>
      <p>
        Set the next build number. The number must be larger than the current build number. Integer
        values only.
      </p>
      <p>Optional field.</p>
    </div>
  ),
  active: (
    <div>
      <p>
        <strong>Active</strong>
      </p>
      <p>
        Click <code>Yes</code> to make the Version active.
      </p>
      <p>
        Click <code>No</code> to make the Version inactive.
      </p>
    </div>
  ),
};

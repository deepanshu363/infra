namespace RadarBackend.Attributes
{
    /// <summary>
    /// When this attribute is applied to a property of a model
    /// that is passed as a argument to a controller method,
    /// the value of that property will not be written to the debug logs.
    ///
    /// Note: does not work on nested properties.
    ///
    /// <see cref="Models.Local.Security.LogInModel" />
    /// </summary>
    [AttributeUsage(AttributeTargets.Property)]
    public class MaskValueInLogs : Attribute { }
}

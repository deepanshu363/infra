namespace Provisioner.Factories
{
    /// <summary>
    /// This interface exists so that we can mock ssh commands in unit tests.
    /// </summary>
    public interface ISshCommand
    {
        Task ExecuteAsync();
        int? ExitStatus { get; }
        TimeSpan CommandTimeout { get; set; }
        string Result { get; }
        string Error { get; }
    }
}

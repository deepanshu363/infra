namespace Provisioner.Factories.impl
{
    /// <summary>
    /// Wrapper for SshCommand so that the unit tests can mock ISshCommand.
    /// </summary>
    /// <param name="command">The command to wrap.</param>
    public class SshCommand(Renci.SshNet.SshCommand command) : ISshCommand
    {
        public int? ExitStatus => command.ExitStatus;

        public string Result => command.Result;

        public string Error => command.Error;

        public TimeSpan CommandTimeout
        {
            get => command.CommandTimeout;
            set => command.CommandTimeout = value;
        }

        public Task ExecuteAsync() => command.ExecuteAsync();
    }
}

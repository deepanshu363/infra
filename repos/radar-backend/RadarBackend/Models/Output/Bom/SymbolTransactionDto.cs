using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Bom
{
    public class SymbolTransactionDto : Dto<string>
    {
        public string TransactionId { get; set; }

        public override string Identity() => TransactionId;

        public static SymbolTransactionDto Create(SymbolTransaction symbolTransaction) =>
            new SymbolTransactionDto { TransactionId = symbolTransaction.TransactionId };
    }
}

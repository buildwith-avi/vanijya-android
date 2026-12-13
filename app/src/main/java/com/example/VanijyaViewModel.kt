package com.example

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.database.AppPreferencesState
import com.example.core.database.AppUserEntity
import com.example.core.database.AttendanceEntity
import com.example.core.database.AttendanceMutationUndoSnapshot
import com.example.core.database.AttachmentEntity
import com.example.core.database.AuditLogEntity
import com.example.core.database.AutoLockTimeout
import com.example.core.database.CaPackLogEntity
import com.example.core.database.ItrDatasheetNoteEntity
import com.example.core.database.BankAccountEntity
import com.example.core.database.BankEntryEntity
import com.example.core.database.BankReconciliationEntity
import com.example.core.database.BudgetEntity
import com.example.core.database.CashEntryEntity
import com.example.core.database.CompanyEntity
import com.example.core.database.CoreRepository
import com.example.core.database.FirmActivityLogEntity
import com.example.core.database.FirmDataSummary
import com.example.core.database.EmployeeDocumentEntity
import com.example.core.database.EmployeeEntity
import com.example.core.database.ExpenseCategoryEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.EinvoiceInfoEntity
import com.example.core.database.EwayInfoEntity
import com.example.core.database.GstDueDateEntity
import com.example.core.database.GstExportLogEntity
import com.example.core.database.GstReturnSnapshotEntity
import com.example.core.database.GstSettingEntity
import com.example.core.database.AccountHeadMappingEntity
import com.example.core.database.CapitalEntryEntity
import com.example.core.database.FinancialYearEntity
import com.example.core.database.FyClosingSnapshotEntity
import com.example.core.database.Gstr2bImportEntity
import com.example.core.database.Gstr2bRowEntity
import com.example.core.database.OpeningBalanceEntity
import com.example.core.database.ReportFavouriteEntity
import com.example.core.database.AdvanceTaxPaymentEntity
import com.example.core.database.AssetBlockEntity
import com.example.core.database.DepreciationEntryEntity
import com.example.core.database.FixedAssetEntity
import com.example.core.database.LawSectionMapEntity
import com.example.core.database.TaxInstalmentDateEntity
import com.example.core.database.TaxSettingEntity
import com.example.core.database.TaxSlabEntity
import com.example.core.database.TcsEntryEntity
import com.example.core.database.TdsEntryEntity
import com.example.core.database.TdsSectionEntity
import com.example.core.database.HolidayEntity
import com.example.core.database.LeaveBalanceEntity
import com.example.core.database.LeaveRequestEntity
import com.example.core.database.LeaveTypeEntity
import com.example.core.database.LoanEntity
import com.example.core.database.LoanScheduleEntity
import com.example.core.database.AdvanceLoanEntity
import com.example.core.model.Validators
import com.example.core.database.AdvanceRecoveryEntity
import com.example.core.database.OtherIncomeEntity
import com.example.core.database.PayrollLineEntity
import com.example.core.database.PayrollPaymentEntity
import com.example.core.database.PayrollRunEntity
import com.example.core.database.PayrollSettingEntity
import com.example.core.database.PayslipEntity
import com.example.core.database.SalaryStructureEntity
import com.example.core.database.SettingEntity
import com.example.core.database.HsnMasterEntity
import com.example.core.database.ItemBatchEntity
import com.example.core.database.ItemBundleEntity
import com.example.core.database.ItemCategoryEntity
import com.example.core.database.ItemEntity
import com.example.core.database.ItemSerialEntity
import com.example.core.database.ItemUnitEntity
import com.example.core.database.ItemVariantEntity
import com.example.core.database.PartyAddressEntity
import com.example.core.database.PartyCustomFieldEntity
import com.example.core.database.PartyEntity
import com.example.core.database.PartyGroupEntity
import com.example.core.database.PartyLedgerEntryEntity
import com.example.core.database.PriceListEntity
import com.example.core.database.PriceListItemEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.RoundingModeOption
import com.example.core.database.StockAdjustmentEntity
import com.example.core.database.StockLedgerEntity
import com.example.core.database.StockTransferEntity
import com.example.core.database.ChequeEntity
import com.example.core.database.NumberSeriesEntity
import com.example.core.database.PaymentAllocationEntity
import com.example.core.database.PaymentEntity
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.TaxRateEntity
import com.example.core.database.ThemeMode
import com.example.core.database.TxnChargeEntity
import com.example.core.database.TxnEntity
import com.example.core.database.TxnLineEntity
import com.example.core.database.TxnLinkEntity
import com.example.core.database.TxnTaxLineEntity
import com.example.core.database.UnitConversionEntity
import com.example.core.pdf.PdfPrintSettings
import com.example.core.database.ProductionEntryEntity
import com.example.core.database.ProductionMaterialEntity
import com.example.core.database.StockCostLayerEntity
import com.example.core.database.WarehouseEntity
import com.example.core.model.AppRole
import com.example.core.model.ItemImportPreviewRow
import com.example.core.model.PartyImportPreviewRow
import com.example.core.model.StockCostingMethod
import com.example.feature.onboarding.OnboardingFormData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class VanijyaViewModel @Inject constructor(
    private val repository: CoreRepository
) : ViewModel() {

    val appPrefs: StateFlow<AppPreferencesState> = repository.appPrefs

    private val _isCompaniesLoaded = MutableStateFlow(false)
    val isCompaniesLoaded: StateFlow<Boolean> = _isCompaniesLoaded.asStateFlow()

    private val _isCompletingOnboarding = MutableStateFlow(false)
    val isCompletingOnboarding: StateFlow<Boolean> = _isCompletingOnboarding.asStateFlow()

    private val _onboardingError = MutableStateFlow<String?>(null)
    val onboardingError: StateFlow<String?> = _onboardingError.asStateFlow()

    val companies: StateFlow<List<CompanyEntity>> = repository.observeCompanies()
        .let { flow ->
            kotlinx.coroutines.flow.flow {
                flow.collect { list ->
                    _isCompaniesLoaded.value = true
                    emit(list)
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentlyDeletedCompanies: StateFlow<List<CompanyEntity>> = repository.observeRecentlyDeletedCompanies()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val firmActivityLogs: StateFlow<List<FirmActivityLogEntity>> = repository.observeFirmActivityLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val users: StateFlow<List<AppUserEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeUsers(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taxRates: StateFlow<List<TaxRateEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTaxRates(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val rolePermissions: StateFlow<List<RolePermissionEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeRolePermissions(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val hsnMasterList: StateFlow<List<HsnMasterEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeHsnMaster(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recentAuditLogs: StateFlow<List<AuditLogEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeRecentAuditLogs(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val numberSeries: StateFlow<List<NumberSeriesEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeNumberSeries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 2 FLOWS: PARTIES & KHATA LEDGERS
    // ========================================================================

    val parties: StateFlow<List<PartyEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeParties(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partyAddresses: StateFlow<List<PartyAddressEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePartyAddresses(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partyGroups: StateFlow<List<PartyGroupEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePartyGroups(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partyCustomFields: StateFlow<List<PartyCustomFieldEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePartyCustomFields(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partyLedgerEntries: StateFlow<List<PartyLedgerEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAllPartyLedgerEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 2 FLOWS: ITEMS, STOCK, BATCHES, GODOWNS & PRICE LISTS
    // ========================================================================

    val items: StateFlow<List<ItemEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItems(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemCategories: StateFlow<List<ItemCategoryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemCategories(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemUnits: StateFlow<List<ItemUnitEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemUnits(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val unitConversions: StateFlow<List<UnitConversionEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeUnitConversions(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemBatches: StateFlow<List<ItemBatchEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemBatches(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemSerials: StateFlow<List<ItemSerialEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemSerials(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemVariants: StateFlow<List<ItemVariantEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemVariants(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val warehouses: StateFlow<List<WarehouseEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeWarehouses(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stockLedger: StateFlow<List<StockLedgerEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeStockLedger(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stockAdjustments: StateFlow<List<StockAdjustmentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeStockAdjustments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val stockTransfers: StateFlow<List<StockTransferEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeStockTransfers(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itemBundles: StateFlow<List<ItemBundleEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItemBundles(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceLists: StateFlow<List<PriceListEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePriceLists(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val priceListItems: StateFlow<List<PriceListItemEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePriceListItems(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 4A FLOWS: FIFO COST LAYERS & PRODUCTION / ASSEMBLY
    // ========================================================================

    val stockCostLayers: StateFlow<List<StockCostLayerEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeStockCostLayers(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val productionEntries: StateFlow<List<ProductionEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeProductionEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val productionMaterials: StateFlow<List<ProductionMaterialEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeProductionMaterials(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 3A FLOWS: GST SALES DOCUMENTS, CONVERSIONS, PAYMENTS & CHEQUES
    // ========================================================================

    val transactions: StateFlow<List<TxnEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTransactions(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val txnLines: StateFlow<List<TxnLineEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTxnLines(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val txnCharges: StateFlow<List<TxnChargeEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTxnCharges(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val txnTaxLines: StateFlow<List<TxnTaxLineEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTxnTaxLines(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val txnLinks: StateFlow<List<TxnLinkEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTxnLinks(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val paymentAllocations: StateFlow<List<PaymentAllocationEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePaymentAllocations(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cheques: StateFlow<List<ChequeEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeCheques(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurringTemplates: StateFlow<List<RecurringTemplateEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeRecurringTemplates(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 5A FLOWS: CASH BOOK, BANK ACCOUNTS, BANK ENTRIES & RECONCILIATION
    // ========================================================================

    val bankAccounts: StateFlow<List<BankAccountEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeBankAccounts(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cashEntries: StateFlow<List<CashEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeCashEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bankEntries: StateFlow<List<BankEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeBankEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bankReconciliations: StateFlow<List<BankReconciliationEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeBankReconciliations(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val cashDayClosingSettings: StateFlow<List<SettingEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeCashDayClosingSettings(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 5B FLOWS: EXPENSES, CATEGORIES, OTHER INCOME, BUDGETS, LOANS & EMIS
    // ========================================================================

    val expenseCategories: StateFlow<List<ExpenseCategoryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeExpenseCategories(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeExpenses(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val otherIncomes: StateFlow<List<OtherIncomeEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeOtherIncomes(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val budgets: StateFlow<List<BudgetEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeBudgets(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val loans: StateFlow<List<LoanEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLoans(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val loanSchedules: StateFlow<List<LoanScheduleEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLoanSchedules(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val recurringExpenses: StateFlow<List<RecurringTemplateEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeRecurringExpenses(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 6A FLOWS: EMPLOYEES, SALARY STRUCTURES, ATTENDANCE, LEAVE & HOLIDAYS
    // ========================================================================

    val employees: StateFlow<List<EmployeeEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeEmployees(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val employeeDocuments: StateFlow<List<EmployeeDocumentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeEmployeeDocuments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val salaryStructures: StateFlow<List<SalaryStructureEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeSalaryStructures(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAttendance(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val leaveTypes: StateFlow<List<LeaveTypeEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLeaveTypes(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val leaveBalances: StateFlow<List<LeaveBalanceEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLeaveBalances(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val leaveRequests: StateFlow<List<LeaveRequestEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLeaveRequests(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val holidays: StateFlow<List<HolidayEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeHolidays(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 6B FLOWS: PAYROLL, PAYMENTS, ADVANCES, RECOVERIES & PAYSLIPS
    // ========================================================================

    val payrollSettings: StateFlow<List<PayrollSettingEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayrollSettings(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payrollRuns: StateFlow<List<PayrollRunEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayrollRuns(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payrollLines: StateFlow<List<PayrollLineEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayrollLines(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payrollPayments: StateFlow<List<PayrollPaymentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayrollPayments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val advanceLoans: StateFlow<List<AdvanceLoanEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAdvanceLoans(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val advanceRecoveries: StateFlow<List<AdvanceRecoveryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAdvanceRecoveries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val payslips: StateFlow<List<PayslipEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePayslips(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 7A-1 FLOWS: GST SETTINGS, RETURN SNAPSHOTS & EXPORT LOGS
    // ========================================================================

    val gstSettings: StateFlow<List<GstSettingEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstSettings(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gstReturnSnapshots: StateFlow<List<GstReturnSnapshotEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstReturnSnapshots(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gstExportLogs: StateFlow<List<GstExportLogEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstExportLogs(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 7A-2 FLOWS: DUE DATES, E-INVOICE, E-WAY BILL & GSTR-2B
    // ========================================================================

    val gstDueDates: StateFlow<List<GstDueDateEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstDueDates(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val einvoiceInfos: StateFlow<List<EinvoiceInfoEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeEinvoiceInfos(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ewayInfos: StateFlow<List<EwayInfoEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeEwayInfos(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gstr2bImports: StateFlow<List<Gstr2bImportEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstr2bImports(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gstr2bRows: StateFlow<List<Gstr2bRowEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeGstr2bRows(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 7B-1 FLOWS: OPENING BALANCES, CAPITAL/DRAWINGS, ACCOUNT HEADS,
    //                  FY CLOSING SNAPSHOTS & REPORT FAVOURITES
    // ========================================================================

    val openingBalances: StateFlow<List<OpeningBalanceEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeOpeningBalances(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val capitalEntries: StateFlow<List<CapitalEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeCapitalEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val accountHeadMappings: StateFlow<List<AccountHeadMappingEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAccountHeadMappings(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fyClosingSnapshots: StateFlow<List<FyClosingSnapshotEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeFyClosingSnapshots(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val reportFavourites: StateFlow<List<ReportFavouriteEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeReportFavourites(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ========================================================================
    // STEP 7B-2 FLOWS: INCOME-TAX SUPPORT DATA (11 EDITABLE TABLES)
    // ========================================================================

    val taxSettings: StateFlow<List<TaxSettingEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTaxSettings(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val lawSectionMaps: StateFlow<List<LawSectionMapEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeLawSectionMaps(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val assetBlocks: StateFlow<List<AssetBlockEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAssetBlocks(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val fixedAssets: StateFlow<List<FixedAssetEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeFixedAssets(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val depreciationEntries: StateFlow<List<DepreciationEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeDepreciationEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tdsSections: StateFlow<List<TdsSectionEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTdsSections(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tdsEntries: StateFlow<List<TdsEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTdsEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val tcsEntries: StateFlow<List<TcsEntryEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTcsEntries(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val advanceTaxPayments: StateFlow<List<AdvanceTaxPaymentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAdvanceTaxPayments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taxSlabs: StateFlow<List<TaxSlabEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTaxSlabs(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val taxInstalmentDates: StateFlow<List<TaxInstalmentDateEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeTaxInstalmentDates(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Step 7B-3 Flows — ITR Data Sheet Notes, CA Pack History, Attachments & Live Progress
    val caPackLogs: StateFlow<List<CaPackLogEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeCaPackLogs(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val itrDatasheetNotes: StateFlow<List<ItrDatasheetNoteEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeItrDatasheetNotes(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val attachments: StateFlow<List<AttachmentEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeAttachments(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val caPackProgress: StateFlow<com.example.core.model.CaPackBuildProgress> =
        com.example.core.model.CaPackProgressBus.progress

    // Step 8A Flows — Encrypted .vbk Backup & Restore Engine
    val backupLogs: StateFlow<List<com.example.core.database.BackupLogEntity>> = repository
        .observeBackupLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val restoreLogs: StateFlow<List<com.example.core.database.RestoreLogEntity>> = repository
        .observeRestoreLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val vbkBackupProgress: StateFlow<com.example.core.backup.VbkBackupUiProgress> =
        com.example.core.backup.VbkBackupProgressBus.progress

    private val _vbkRestoreUiState = MutableStateFlow(com.example.feature.settings.VbkRestoreUiState())
    val vbkRestoreUiState: StateFlow<com.example.feature.settings.VbkRestoreUiState> =
        _vbkRestoreUiState.asStateFlow()

    private val _pendingSafetySnapshotPath = MutableStateFlow(repository.getPendingSafetySnapshotPath())
    val pendingSafetySnapshotPath: StateFlow<String> = _pendingSafetySnapshotPath.asStateFlow()

    private val _hasAppLockConfigured = MutableStateFlow(false)
    val hasAppLockConfigured: StateFlow<Boolean> = _hasAppLockConfigured.asStateFlow()

    fun getLastBackupTimestampMs(): Long = repository.getLastBackupTimestampMs()

    private val pinRateLimiter = com.example.core.security.PinRateLimiter(repository.applicationContext())

    private val _pinRateLimitStatus = MutableStateFlow(pinRateLimiter.currentStatus())
    val pinRateLimitStatus: StateFlow<com.example.core.security.PinRateLimitStatus> =
        _pinRateLimitStatus.asStateFlow()

    val recentSearches: StateFlow<List<com.example.core.database.RecentSearchEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observeRecentSearches(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val partyNotes: StateFlow<List<com.example.core.database.PartyNoteEntity>> = appPrefs
        .flatMapLatest { prefs ->
            if (prefs.activeCompanyId.isBlank()) flowOf(emptyList())
            else repository.observePartyNotes(prefs.activeCompanyId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _dataIntegrityReport = MutableStateFlow<com.example.core.database.DataIntegrityReport?>(null)
    val dataIntegrityReport: StateFlow<com.example.core.database.DataIntegrityReport?> =
        _dataIntegrityReport.asStateFlow()

    private val _isVaultLocked = MutableStateFlow(
        repository.appPrefs.value.onboardingCompleted && repository.appPrefs.value.appLockEnabled
    )
    val isVaultLocked: StateFlow<Boolean> = _isVaultLocked.asStateFlow()

    private val _pinErrorMessage = MutableStateFlow<String?>(null)
    val pinErrorMessage: StateFlow<String?> = _pinErrorMessage.asStateFlow()

    private var lastBackgroundTimestampMs: Long = 0L

    private fun syncWidgetLockState(locked: Boolean) {
        com.example.core.widget.WidgetSnapshotStore.updateLockState(
            context = repository.applicationContext(),
            isLocked = locked,
            hideWidgetsOnLock = appPrefs.value.hideWidgetsOnLock
        )
    }

    fun syncWidgetSummarySnapshot(
        businessName: String,
        todaySalesPaise: Long,
        cashBalancePaise: Long
    ) {
        val prefs = appPrefs.value
        com.example.core.widget.WidgetSnapshotStore.saveAndRefresh(
            context = repository.applicationContext(),
            snapshot = com.example.core.widget.WidgetSummarySnapshot(
                businessName = businessName,
                todaySalesPaise = todaySalesPaise,
                cashBalancePaise = cashBalancePaise,
                decimals = prefs.decimalPlaces,
                hideAmounts = prefs.hideAmounts,
                hideWidgetsOnLock = prefs.hideWidgetsOnLock,
                isVaultLocked = _isVaultLocked.value
            )
        )
    }

    fun refreshPinRateLimitStatus() {
        _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
    }

    fun onAppBackgrounded() {
        val prefs = appPrefs.value
        if (!prefs.appLockEnabled) return
        lastBackgroundTimestampMs = System.currentTimeMillis()
        if (prefs.onboardingCompleted &&
            prefs.autoLockTimeout == AutoLockTimeout.IMMEDIATELY
        ) {
            _isVaultLocked.value = true
            syncWidgetLockState(true)
        }
    }

    fun onAppResumed() {
        refreshPinRateLimitStatus()
        val prefs = appPrefs.value
        if (!prefs.appLockEnabled) {
            if (_isVaultLocked.value) {
                _isVaultLocked.value = false
                syncWidgetLockState(false)
            }
            return
        }
        if (!prefs.onboardingCompleted || lastBackgroundTimestampMs == 0L) return
        val elapsed = System.currentTimeMillis() - lastBackgroundTimestampMs
        if (elapsed >= prefs.autoLockTimeout.timeoutMs) {
            _isVaultLocked.value = true
            syncWidgetLockState(true)
        }
    }

    fun lockVaultNow() {
        if (!appPrefs.value.appLockEnabled) return
        _isVaultLocked.value = true
        syncWidgetLockState(true)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        repository.updatePreferences {
            it.copy(
                appLockEnabled = enabled,
                appLockTipDismissed = if (enabled) true else it.appLockTipDismissed
            )
        }
        if (!enabled) {
            _isVaultLocked.value = false
            syncWidgetLockState(false)
        }
        viewModelScope.launch {
            _hasAppLockConfigured.value = repository.hasAppLockConfigured()
            repository.recordSecurityAuditEvent(
                action = if (enabled) "APP_LOCK_ENABLED" else "APP_LOCK_DISABLED",
                summary = if (enabled) "App lock turned on" else "App lock turned off"
            )
        }
    }

    fun createPinAndEnableAppLock(
        newPin: String,
        enableBiometric: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val (ok, msg) = repository.createOwnerPinAndEnableLock(newPin, enableBiometric)
            _hasAppLockConfigured.value = repository.hasAppLockConfigured()
            onResult(ok, msg)
        }
    }

    fun dismissAppLockTip() {
        repository.updatePreferences { it.copy(appLockTipDismissed = true) }
    }

    fun unlockWithBiometric() {
        pinRateLimiter.recordSuccess()
        _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
        _pinErrorMessage.value = null
        _isVaultLocked.value = false
        syncWidgetLockState(false)
        viewModelScope.launch {
            repository.recordSecurityAuditEvent(
                action = "BIOMETRIC_UNLOCKED",
                summary = "Unlocked vault via biometric / device credential"
            )
        }
    }

    fun unlockWithPin(pin: String) {
        viewModelScope.launch {
            val status = pinRateLimiter.currentStatus()
            _pinRateLimitStatus.value = status
            if (status.isLockedOut) {
                _pinErrorMessage.value = "Too many wrong attempts. Try again in ${status.formattedRemaining()}."
                repository.recordSecurityAuditEvent(
                    action = "PIN_RATE_LIMITED",
                    summary = "Blocked PIN attempt during ${status.formattedRemaining()} cooldown"
                )
                return@launch
            }
            val matchedUser = repository.switchUserByPin(pin)
            if (matchedUser != null) {
                pinRateLimiter.recordSuccess()
                _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
                _pinErrorMessage.value = null
                _isVaultLocked.value = false
                syncWidgetLockState(false)
                repository.recordSecurityAuditEvent(
                    action = "PIN_UNLOCKED",
                    summary = "Unlocked vault as ${matchedUser.fullName} (${matchedUser.role})"
                )
            } else {
                val updated = pinRateLimiter.recordFailedAttempt()
                _pinRateLimitStatus.value = updated
                _pinErrorMessage.value = if (updated.isLockedOut) {
                    "Too many incorrect attempts (${updated.failedAttempts}). Try again in ${updated.formattedRemaining()}."
                } else {
                    "Incorrect 6-digit PIN (attempt ${updated.failedAttempts}). Try your Owner PIN or Role PIN."
                }
                repository.recordSecurityAuditEvent(
                    action = "PIN_FAILED",
                    summary = "Failed vault unlock attempt #${updated.failedAttempts}"
                )
            }
        }
    }

    fun clearPinError() {
        _pinErrorMessage.value = null
    }

    fun clearOnboardingError() {
        _onboardingError.value = null
    }

    fun dismissGettingStartedCard() {
        repository.updatePreferences { it.copy(gettingStartedDismissed = true) }
    }

    fun completeOnboarding(
        form: OnboardingFormData,
        operationId: String? = null,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        if (_isCompletingOnboarding.value) return
        val trimmedName = form.businessName.trim()
        if (trimmedName.isEmpty()) {
            val msg = "Business / Trade Name is required."
            _onboardingError.value = msg
            onResult(false, msg)
            return
        }
        if (form.appLockEnabled && form.ownerPin.length != 6) {
            val msg = "Please enter a 6-digit PIN or choose Skip for now."
            _onboardingError.value = msg
            onResult(false, msg)
            return
        }
        _isCompletingOnboarding.value = true
        _onboardingError.value = null
        viewModelScope.launch {
            try {
                repository.createBusinessWithDefaults(
                    businessName = trimmedName,
                    legalName = form.legalName.trim(),
                    address = form.address.trim(),
                    phone = form.phone.trim(),
                    email = form.email.trim(),
                    gstin = form.gstin.trim(),
                    pan = form.pan.trim(),
                    stateCode = form.stateCode,
                    stateName = form.stateName,
                    businessType = form.businessType,
                    gstMode = form.gstMode,
                    fyStartMonth = form.fyStartMonth,
                    upiId = form.upiId.trim(),
                    bankName = form.bankName.trim(),
                    bankAccountNo = form.bankAccountNo.trim(),
                    bankIfsc = form.bankIfsc.trim(),
                    logoUri = form.logoUri,
                    signatureUri = form.signatureUri,
                    ownerPin = form.ownerPin,
                    biometricEnabled = form.biometricEnabled,
                    languageCode = form.languageCode,
                    appLockEnabled = form.appLockEnabled,
                    setupOperationId = operationId
                )
                com.example.core.diagnostics.DraftPersistenceStore.clearDraft(
                    repository.applicationContext(),
                    "onboarding_setup_draft_v1"
                )
                _hasAppLockConfigured.value = repository.hasAppLockConfigured()
                // Land straight on Dashboard after setup instead of immediately locking the user out.
                _isVaultLocked.value = false
                syncWidgetLockState(false)
                _isCompletingOnboarding.value = false
                onResult(true, null)
            } catch (err: Exception) {
                com.example.core.diagnostics.AppDiagnosticsStore.recordError(
                    repository.applicationContext(),
                    "OnboardingSetup",
                    err
                )
                val msg = err.message ?: "Could not create your business profile. Please try again."
                _onboardingError.value = msg
                _isCompletingOnboarding.value = false
                onResult(false, msg)
            }
        }
    }

    fun applyLanguage(languageCode: String) {
        repository.updatePreferences { it.copy(languageCode = languageCode) }
        val locales = LocaleListCompat.forLanguageTags(languageCode)
        AppCompatDelegate.setApplicationLocales(locales)
    }

    fun toggleHideAmounts() {
        repository.updatePreferences { it.copy(hideAmounts = !it.hideAmounts) }
    }

    fun switchCompany(company: CompanyEntity) {
        viewModelScope.launch {
            repository.switchCompany(company)
        }
    }

    fun inspectFirmData(companyId: String, onResult: (FirmDataSummary) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val summary = repository.inspectFirmData(companyId)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(summary)
            }
        }
    }

    fun backupSingleFirm(
        company: CompanyEntity,
        destinationUri: android.net.Uri?,
        password: CharArray?,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = repository.backupSingleFirm(company, destinationUri, password)
            password?.fill('\u0000')
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                res.onSuccess { b ->
                    onResult(true, "Saved ${b.fileName}")
                }.onFailure { err ->
                    onResult(false, err.message ?: "Backup failed")
                }
            }
        }
    }

    fun softDeleteFirm(companyId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = repository.softDeleteFirm(companyId, appPrefs.value.activeUserRole)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                res.onSuccess { s ->
                    onResult(true, "Moved ${s.businessName} to Recently deleted (30 days)")
                }.onFailure { err ->
                    onResult(false, err.message ?: "Could not delete firm")
                }
            }
        }
    }

    fun restoreFirm(companyId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = repository.restoreFirm(companyId, appPrefs.value.activeUserRole)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                res.onSuccess { name ->
                    onResult(true, "Restored $name")
                }.onFailure { err ->
                    onResult(false, err.message ?: "Could not restore firm")
                }
            }
        }
    }

    fun permanentlyDeleteFirm(companyId: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = repository.permanentlyDeleteFirm(companyId, appPrefs.value.activeUserRole)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                res.onSuccess {
                    onResult(true, "Firm permanently deleted")
                }.onFailure { err ->
                    onResult(false, err.message ?: "Could not delete firm")
                }
            }
        }
    }

    fun createAdditionalCompany(name: String, gstin: String) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        viewModelScope.launch {
            val current = appPrefs.value
            val (existingHash, existingSalt) = repository.getExistingOwnerCredentials()
            val lockEnabledForNewFirm = current.appLockEnabled && existingHash.isNotBlank() && existingSalt.isNotBlank()
            val cleanGstin = gstin.trim().uppercase()
            val detectedState = Validators.extractStateFromGstin(cleanGstin)
            val detectedPan = Validators.extractPanFromGstin(cleanGstin).orEmpty()
            runCatching {
                repository.createBusinessWithDefaults(
                    businessName = trimmedName,
                    legalName = trimmedName,
                    address = "",
                    phone = "",
                    email = "",
                    gstin = cleanGstin,
                    pan = detectedPan,
                    stateCode = detectedState?.code.orEmpty(),
                    stateName = detectedState?.name.orEmpty(),
                    businessType = "",
                    gstMode = if (cleanGstin.isNotBlank()) "REGULAR_GST" else "",
                    fyStartMonth = current.fyStartMonth,
                    upiId = "",
                    bankName = "",
                    bankAccountNo = "",
                    bankIfsc = "",
                    logoUri = "",
                    signatureUri = "",
                    ownerPin = "",
                    biometricEnabled = current.biometricEnabled && lockEnabledForNewFirm,
                    languageCode = current.languageCode,
                    appLockEnabled = lockEnabledForNewFirm,
                    ownerName = current.activeUserName.ifBlank { "Owner" },
                    existingPinHash = existingHash,
                    existingPinSalt = existingSalt
                )
            }
        }
    }

    fun switchUserByPin(pin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val status = pinRateLimiter.currentStatus()
            _pinRateLimitStatus.value = status
            if (status.isLockedOut) {
                onResult(false, "PIN entry locked for ${status.formattedRemaining()}. Please wait.")
                return@launch
            }
            val user = repository.switchUserByPin(pin)
            if (user != null) {
                pinRateLimiter.recordSuccess()
                _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
                onResult(true, "Switched to ${user.fullName} (${user.role})")
            } else {
                val updated = pinRateLimiter.recordFailedAttempt()
                _pinRateLimitStatus.value = updated
                repository.recordSecurityAuditEvent(
                    action = "SWITCH_USER_PIN_FAILED",
                    summary = "Failed Switch User PIN attempt #${updated.failedAttempts}"
                )
                val msg = if (updated.isLockedOut) {
                    "Too many wrong PINs. Wait ${updated.formattedRemaining()}."
                } else {
                    "No user found matching that 6-digit PIN"
                }
                onResult(false, msg)
            }
        }
    }

    fun saveBusinessProfile(updatedCompany: CompanyEntity) {
        viewModelScope.launch {
            repository.updateCompanyProfile(updatedCompany)
        }
    }

    fun saveInvoiceSettings(prefix: String, startingNumber: Long, fyStartMonth: Int) {
        viewModelScope.launch {
            repository.updateInvoiceSettings(prefix, startingNumber, fyStartMonth)
        }
    }

    fun updateRoundingMode(mode: RoundingModeOption) {
        repository.updatePreferences {
            it.copy(
                roundingMode = mode,
                roundingNearestRupee = mode == RoundingModeOption.NEAREST
            )
        }
    }

    fun updateDecimals(decimals: Int) {
        repository.updatePreferences { it.copy(decimalPlaces = decimals) }
    }

    fun updateDateFormat(pattern: String) {
        repository.updatePreferences { it.copy(dateFormatPattern = pattern) }
    }

    fun updateShowVanijyaPdfFooter(show: Boolean) {
        repository.updatePreferences {
            it.copy(
                showVanijyaPdfFooter = show,
                pdfPrintSettings = it.pdfPrintSettings.copy(showVanijyaFooter = show)
            )
        }
    }

    fun updatePdfPrintSettings(transform: (PdfPrintSettings) -> PdfPrintSettings) {
        repository.updatePreferences { state ->
            val next = transform(state.pdfPrintSettings)
            state.copy(
                pdfPrintSettings = next,
                showVanijyaPdfFooter = next.showVanijyaFooter
            )
        }
    }

    fun updateTheme(mode: ThemeMode) {
        repository.updatePreferences { it.copy(themeMode = mode) }
    }

    fun updateReduceGlassEffects(reduce: Boolean) {
        repository.updatePreferences { it.copy(reduceGlassEffects = reduce) }
    }

    fun updateAutoLock(timeout: AutoLockTimeout) {
        repository.updatePreferences { it.copy(autoLockTimeout = timeout) }
    }

    fun updateHideAmounts(hide: Boolean) {
        repository.updatePreferences { it.copy(hideAmounts = hide) }
    }

    fun updateBlockScreenshots(block: Boolean) {
        repository.updatePreferences { it.copy(blockScreenshots = block) }
    }

    fun updateHideWidgetsOnLock(hide: Boolean) {
        repository.updatePreferences { it.copy(hideWidgetsOnLock = hide) }
        syncWidgetLockState(_isVaultLocked.value)
    }

    fun updateNotificationPreferences(
        next: com.example.core.notifications.NotificationPreferences
    ) {
        repository.updatePreferences { it.copy(notificationPreferences = next) }
    }

    suspend fun searchGlobalDatabase(query: String): com.example.core.database.GlobalDbSearchHits {
        val companyId = appPrefs.value.activeCompanyId.ifBlank {
            companies.value.firstOrNull()?.id.orEmpty()
        }
        return repository.searchGlobalDatabase(companyId, query)
    }

    fun recordRecentSearch(query: String) {
        viewModelScope.launch {
            repository.recordRecentSearch(query)
        }
    }

    fun clearRecentSearches() {
        viewModelScope.launch {
            repository.clearRecentSearches()
        }
    }

    fun addPartyNote(
        partyId: String,
        partyName: String,
        noteText: String,
        followUpAtMs: Long?,
        onResult: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val saved = repository.addPartyNote(partyId, partyName, noteText, followUpAtMs)
            if (saved != null) {
                onResult(true, if (followUpAtMs != null) "Follow-up saved" else "Note added")
            } else {
                onResult(false, "Please enter a note.")
            }
        }
    }

    fun togglePartyNoteCompleted(noteId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.togglePartyNoteCompleted(noteId, completed)
        }
    }

    fun deletePartyNote(noteId: String) {
        viewModelScope.launch {
            repository.deletePartyNote(noteId)
        }
    }

    fun runDataIntegrityDiagnostics(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val report = repository.runDataIntegrityDiagnostics()
            _dataIntegrityReport.value = report
            if (report != null) {
                onComplete(
                    report.isHealthy,
                    if (report.isHealthy) "Integrity check passed: all checks clean."
                    else "Integrity check found ${report.totalIssueCount} issue(s) to review."
                )
            } else {
                onComplete(false, "Unable to run integrity check.")
            }
        }
    }

    fun repairBalancesAndOrphans(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val (ok, msg) = repository.repairBalancesAndOrphans()
            _dataIntegrityReport.value = repository.runDataIntegrityDiagnostics()
            onComplete(ok, msg)
        }
    }

    fun rebuildSearchIndexes(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val (ok, msg) = repository.rebuildSearchIndexes()
            _dataIntegrityReport.value = repository.runDataIntegrityDiagnostics()
            onComplete(ok, msg)
        }
    }

    fun optimizeDatabase(onComplete: (Boolean, String) -> Unit = { _, _ -> }) {
        viewModelScope.launch {
            val (ok, msg) = repository.optimizeDatabase()
            _dataIntegrityReport.value = repository.runDataIntegrityDiagnostics()
            onComplete(ok, msg)
        }
    }

    fun addCustomRoleWithUser(
        fullName: String,
        customRoleName: String,
        pin: String,
        modulePermissions: List<RolePermissionEntity>,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val created = repository.addCustomRoleWithUser(
                fullName = fullName,
                customRoleName = customRoleName,
                pin = pin,
                modulePermissions = modulePermissions
            )
            if (created != null) {
                onResult(true, "Added ${created.fullName} (${created.role})")
            } else {
                onResult(false, "Check user name, custom role name, and 6-digit PIN.")
            }
        }
    }

    fun updateBiometricEnabled(enabled: Boolean) {
        repository.updatePreferences { it.copy(biometricEnabled = enabled) }
    }

    fun changePin(currentPin: String, newPin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val status = pinRateLimiter.currentStatus()
            _pinRateLimitStatus.value = status
            if (status.isLockedOut) {
                onResult(false, "PIN verification locked for ${status.formattedRemaining()}.")
                return@launch
            }
            val ok = repository.changeActiveUserPin(currentPin, newPin)
            if (ok) {
                pinRateLimiter.recordSuccess()
                _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
                repository.recordSecurityAuditEvent(
                    action = "PIN_CHANGED",
                    summary = "Active user updated 6-digit PIN"
                )
                onResult(true, "PIN updated")
            } else {
                val updated = pinRateLimiter.recordFailedAttempt()
                _pinRateLimitStatus.value = updated
                val msg = if (updated.isLockedOut) {
                    "Too many failed attempts. Wait ${updated.formattedRemaining()}."
                } else {
                    "Current 6-digit PIN is incorrect"
                }
                onResult(false, msg)
            }
        }
    }

    fun addLocalUser(name: String, role: AppRole, pin: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val created = repository.addLocalUser(name, role, pin)
            if (created != null) {
                onResult(true, "Added ${created.fullName}")
            } else {
                onResult(false, "Could not add user. Check name and 6-digit PIN.")
            }
        }
    }

    fun updateTaxRate(rate: TaxRateEntity) {
        viewModelScope.launch {
            repository.updateTaxRate(rate)
        }
    }

    fun updateRolePermission(permission: RolePermissionEntity) {
        viewModelScope.launch {
            repository.updateRolePermission(permission)
            repository.recordSecurityAuditEvent(
                action = "ROLE_PERMISSION_UPDATED",
                summary = "Updated ${permission.role} / ${permission.module} permissions"
            )
        }
    }

    fun verifyPinOnly(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val status = pinRateLimiter.currentStatus()
            _pinRateLimitStatus.value = status
            if (status.isLockedOut) {
                onResult(false)
                return@launch
            }
            val matched = repository.verifyPinForActiveCompany(pin)
            if (matched != null) {
                pinRateLimiter.recordSuccess()
                _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
                onResult(true)
            } else {
                _pinRateLimitStatus.value = pinRateLimiter.recordFailedAttempt()
                onResult(false)
            }
        }
    }

    fun verifyPinAndResetApp(pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val matched = repository.verifyPinForActiveCompany(pin)
            if (matched != null) {
                repository.resetEntireApp()
                pinRateLimiter.recordSuccess()
                _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
                _hasAppLockConfigured.value = false
                _isVaultLocked.value = false
                (repository.applicationContext() as? VanijyaApp)?.finalizeHardResetAsync()
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun resetAppAfterBiometric() {
        viewModelScope.launch {
            repository.resetEntireApp()
            pinRateLimiter.recordSuccess()
            _pinRateLimitStatus.value = pinRateLimiter.currentStatus()
            _hasAppLockConfigured.value = false
            _isVaultLocked.value = false
            (repository.applicationContext() as? VanijyaApp)?.finalizeHardResetAsync()
        }
    }

    // ========================================================================
    // STEP 2 VIEWMODEL ACTIONS
    // ========================================================================

    fun saveParty(
        party: PartyEntity,
        addresses: List<PartyAddressEntity>,
        customFields: List<PartyCustomFieldEntity>
    ) {
        viewModelScope.launch {
            repository.savePartyWithDetails(party, addresses, customFields)
        }
    }

    fun recordPartyLedgerMovement(entry: PartyLedgerEntryEntity) {
        viewModelScope.launch {
            repository.recordPartyLedgerMovement(entry)
        }
    }

    fun deleteParties(partyIds: List<String>) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank() || partyIds.isEmpty()) return
        viewModelScope.launch {
            repository.deleteParties(companyId, partyIds)
        }
    }

    fun bulkImportParties(rows: List<PartyImportPreviewRow>, onResult: (Int) -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val count = repository.bulkImportParties(companyId, rows)
            onResult(count)
        }
    }

    fun savePartyGroup(name: String, description: String, discountBps: Int) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.savePartyGroup(companyId, name, description, discountBps)
        }
    }

    fun saveItem(
        item: ItemEntity,
        initialBatch: ItemBatchEntity? = null,
        variants: List<ItemVariantEntity> = emptyList(),
        serials: List<ItemSerialEntity> = emptyList(),
        bundles: List<ItemBundleEntity> = emptyList()
    ) {
        viewModelScope.launch {
            repository.saveItemWithDetails(item, initialBatch, variants, serials, bundles)
        }
    }

    fun recordStockAdjustment(adjustment: StockAdjustmentEntity) {
        viewModelScope.launch {
            repository.recordStockAdjustment(adjustment)
        }
    }

    fun recordStockTransfer(transfer: StockTransferEntity) {
        viewModelScope.launch {
            repository.recordStockTransfer(transfer)
        }
    }

    fun bulkUpdateItemPricesAndTax(
        itemIds: List<String>,
        priceChangeBps: Int,
        newTaxRateBps: Int?,
        onResult: (Int) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val updated = repository.bulkUpdateItemPricesAndTax(companyId, itemIds, priceChangeBps, newTaxRateBps)
            onResult(updated)
        }
    }

    fun bulkImportItems(rows: List<ItemImportPreviewRow>, onResult: (Int) -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val count = repository.bulkImportItems(companyId, rows)
            onResult(count)
        }
    }

    fun saveItemCategory(name: String, description: String) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.saveItemCategory(companyId, name, description)
        }
    }

    fun saveWarehouse(
        name: String,
        code: String,
        address: String,
        inchargeName: String,
        phone: String
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.saveWarehouse(companyId, name, code, address, inchargeName, phone)
        }
    }

    // ========================================================================
    // STEP 3A VIEWMODEL ACTIONS: SALES DOCUMENTS, CONVERSIONS, PAYMENTS & CHEQUES
    // ========================================================================

    fun saveOrUpdateSalesDocument(
        header: TxnEntity,
        lines: List<TxnLineEntity>,
        charges: List<TxnChargeEntity>,
        taxLines: List<TxnTaxLineEntity>,
        sourceTxnIdForConversion: String? = null,
        conversionRelationship: String? = null,
        immediatePaymentReceivedPaise: Long = 0L,
        immediatePaymentModesJson: String = "CASH",
        immediateBankAccountId: String = "",
        onSaved: (TxnEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveOrUpdateSalesDocument(
                header = header,
                lines = lines,
                charges = charges,
                taxLines = taxLines,
                sourceTxnIdForConversion = sourceTxnIdForConversion,
                conversionRelationship = conversionRelationship,
                immediatePaymentReceivedPaise = immediatePaymentReceivedPaise,
                immediatePaymentModesJson = immediatePaymentModesJson,
                immediateBankAccountId = immediateBankAccountId
            )
            onSaved(saved)
        }
    }

    fun cancelSalesDocument(
        txnId: String,
        cancelReason: String,
        onCancelled: (TxnEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val res = repository.cancelSalesDocument(companyId, txnId, cancelReason)
            onCancelled(res)
        }
    }

    fun convertSalesDocument(
        sourceTxnId: String,
        targetDocType: String,
        onConverted: (TxnEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val converted = repository.convertSalesDocument(companyId, sourceTxnId, targetDocType)
            onConverted(converted)
        }
    }

    fun recordPaymentWithAllocations(
        payment: PaymentEntity,
        allocations: List<PaymentAllocationEntity>,
        cheque: ChequeEntity? = null,
        onSaved: (PaymentEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.recordPaymentWithAllocations(payment, allocations, cheque)
            onSaved(saved)
        }
    }

    fun deletePayment(
        paymentId: String,
        reason: String = "",
        onDeleted: (Boolean) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val ok = repository.deletePayment(companyId, paymentId, reason)
            onDeleted(ok)
        }
    }

    // ========================================================================
    // STEP 5A VIEWMODEL ACTIONS: CASH BOOK, BANK ACCOUNTS, TRANSFERS & RECON
    // ========================================================================

    fun saveBankAccount(
        account: BankAccountEntity,
        onSaved: (BankAccountEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveBankAccount(account)
            onSaved(saved)
        }
    }

    fun saveCashEntry(
        entry: CashEntryEntity,
        onSaved: (CashEntryEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveCashEntry(entry)
            onSaved(saved)
        }
    }

    fun deleteCashEntry(entryId: String, onDeleted: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.deleteCashEntry(companyId, entryId)
            onDeleted()
        }
    }

    fun saveBankEntry(
        entry: BankEntryEntity,
        onSaved: (BankEntryEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveBankEntry(entry)
            onSaved(saved)
        }
    }

    fun deleteBankEntry(entryId: String, onDeleted: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.deleteBankEntry(companyId, entryId)
            onDeleted()
        }
    }

    fun recordTransfer(
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long,
        transferDate: Long,
        referenceNo: String = "",
        note: String = "",
        onSaved: (String) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val groupId = repository.recordTransfer(
                companyId = companyId,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amountPaise = amountPaise,
                transferDate = transferDate,
                referenceNo = referenceNo,
                note = note
            )
            onSaved(groupId)
        }
    }

    fun markBankEntryReconciled(
        bankEntryId: String,
        cleared: Boolean,
        statementDate: Long,
        statementParticulars: String = "",
        statementReference: String = "",
        onUpdated: (BankEntryEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val updated = repository.markBankEntryReconciled(
                companyId = companyId,
                bankEntryId = bankEntryId,
                cleared = cleared,
                statementDate = statementDate,
                statementParticulars = statementParticulars,
                statementReference = statementReference
            )
            onUpdated(updated)
        }
    }

    fun applyCsvReconciliationMatches(
        bankAccountId: String,
        matches: List<Triple<String, Long, Pair<String, String>>>,
        unmatchedRecords: List<BankReconciliationEntity>,
        onApplied: (Int) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val clearedCount = repository.applyCsvReconciliationMatches(
                companyId = companyId,
                bankAccountId = bankAccountId,
                matches = matches,
                unmatchedRecords = unmatchedRecords
            )
            onApplied(clearedCount)
        }
    }

    fun saveCashDayClosing(
        record: com.example.core.model.CashDayClosingRecord,
        onSaved: () -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.saveCashDayClosing(companyId, record)
            onSaved()
        }
    }

    fun updateChequeStatus(
        chequeId: String,
        newStatus: String,
        bounceChargesPaise: Long = 0L,
        bounceReason: String = "",
        onUpdated: (ChequeEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val updated = repository.updateChequeStatus(
                companyId = companyId,
                chequeId = chequeId,
                newStatus = newStatus,
                bounceChargesPaise = bounceChargesPaise,
                bounceReason = bounceReason
            )
            onUpdated(updated)
        }
    }

    fun saveRecurringTemplate(template: RecurringTemplateEntity) {
        viewModelScope.launch {
            repository.saveRecurringTemplate(template)
        }
    }

    fun runRecurringTemplateNow(
        templateId: String,
        onGenerated: (TxnEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val generated = repository.runRecurringTemplateNow(companyId, templateId)
            onGenerated(generated)
        }
    }

    fun setStockCostingMethod(method: StockCostingMethod) {
        repository.updatePreferences { it.copy(stockCostingMethod = method) }
    }

    fun recordProductionEntry(
        entry: ProductionEntryEntity,
        materials: List<ProductionMaterialEntity>,
        onSaved: (ProductionEntryEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.recordProductionEntry(entry, materials)
            onSaved(saved)
        }
    }

    private val _reconciliationReport = MutableStateFlow<com.example.core.model.ReconciliationReport?>(null)
    val reconciliationReport: StateFlow<com.example.core.model.ReconciliationReport?> = _reconciliationReport.asStateFlow()

    fun runReconciliationCheck(onComplete: (com.example.core.model.ReconciliationReport) -> Unit = {}) {
        viewModelScope.launch {
            val report = repository.runReconciliationCheck()
            _reconciliationReport.value = report
            onComplete(report)
        }
    }

    fun fixReconciliationMismatches(
        partyIdsFilter: Set<String>? = null,
        itemIdsFilter: Set<String>? = null,
        onFixed: (Int, Int) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val (fixedParties, fixedItems) = repository.fixReconciliationMismatches(
                partyIdsFilter = partyIdsFilter,
                itemIdsFilter = itemIdsFilter
            )
            _reconciliationReport.value = repository.runReconciliationCheck()
            onFixed(fixedParties, fixedItems)
        }
    }

    // ========================================================================
    // STEP 5B VIEWMODEL ACTIONS: EXPENSES, OTHER INCOME, BUDGETS, LOANS & EMIS
    // ========================================================================

    fun saveExpenseCategory(
        category: ExpenseCategoryEntity,
        onSaved: (ExpenseCategoryEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveExpenseCategory(category)
            onSaved(saved)
        }
    }

    fun saveExpense(
        expense: ExpenseEntity,
        onSaved: (ExpenseEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveExpense(expense)
            onSaved(saved)
        }
    }

    fun deleteExpense(expenseId: String, onDeleted: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.deleteExpense(companyId, expenseId)
            onDeleted()
        }
    }

    fun restoreExpense(expenseId: String, onRestored: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.restoreExpense(companyId, expenseId)
            onRestored()
        }
    }

    fun saveOtherIncome(
        income: OtherIncomeEntity,
        onSaved: (OtherIncomeEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveOtherIncome(income)
            onSaved(saved)
        }
    }

    fun deleteOtherIncome(incomeId: String, onDeleted: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.deleteOtherIncome(companyId, incomeId)
            onDeleted()
        }
    }

    fun saveBudget(
        budget: BudgetEntity,
        onSaved: (BudgetEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveBudget(budget)
            onSaved(saved)
        }
    }

    fun deleteBudget(budgetId: String, onDeleted: () -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            repository.deleteBudget(companyId, budgetId)
            onDeleted()
        }
    }

    fun saveLoanWithSchedule(
        loan: LoanEntity,
        onSaved: (LoanEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val (saved, _) = repository.saveLoanWithSchedule(loan)
            onSaved(saved)
        }
    }

    fun payLoanEmi(
        loanId: String,
        scheduleId: String,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = "",
        onPaid: (LoanScheduleEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val updated = repository.payLoanEmi(
                companyId = companyId,
                loanId = loanId,
                scheduleId = scheduleId,
                paidDateMs = paidDateMs,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                note = note
            )
            onPaid(updated)
        }
    }

    fun recordLoanPrepayment(
        loanId: String,
        prepaymentAmountPaise: Long,
        paidDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        note: String = "",
        onDone: (LoanEntity?) -> Unit = {}
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val updated = repository.recordLoanPrepayment(
                companyId = companyId,
                loanId = loanId,
                prepaymentAmountPaise = prepaymentAmountPaise,
                paidDateMs = paidDateMs,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                note = note
            )
            onDone(updated)
        }
    }

    fun saveRecurringExpenseTemplate(template: RecurringTemplateEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveRecurringExpenseTemplate(template)
            onSaved()
        }
    }

    fun deleteRecurringExpenseTemplate(templateId: String) {
        viewModelScope.launch {
            repository.deleteRecurringExpenseTemplate(templateId)
        }
    }

    fun postRecurringExpenseNow(templateId: String, onPosted: (ExpenseEntity?) -> Unit = {}) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        viewModelScope.launch {
            val posted = repository.postRecurringExpenseNow(companyId, templateId)
            onPosted(posted)
        }
    }

    // ========================================================================
    // STEP 6A ACTIONS: EMPLOYEES, ATTENDANCE, LEAVE & HOLIDAYS
    // ========================================================================

    fun saveEmployee(
        employee: EmployeeEntity,
        salaryStructure: SalaryStructureEntity,
        documents: List<EmployeeDocumentEntity>,
        onSaved: (EmployeeEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveEmployeeWithSalaryAndDocs(employee, salaryStructure, documents)
            onSaved(saved)
        }
    }

    fun toggleEmployeeStatus(employeeId: String, newStatus: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.toggleEmployeeStatus(employeeId, newStatus)
            onDone()
        }
    }

    fun deleteEmployee(employeeId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEmployee(employeeId)
            onDone()
        }
    }

    fun saveEmployeeDocument(doc: EmployeeDocumentEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveEmployeeDocument(doc)
            onDone()
        }
    }

    fun deleteEmployeeDocument(docId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteEmployeeDocument(docId)
            onDone()
        }
    }

    fun markAttendance(
        employeeId: String,
        dateKey: Int,
        status: String,
        leaveTypeId: String = "",
        checkInTime: String = "",
        checkOutTime: String = "",
        overtimeMinutes: Int = 0,
        note: String = "",
        onSaved: (AttendanceMutationUndoSnapshot?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val undo = repository.markAttendance(
                employeeId = employeeId,
                dateKey = dateKey,
                status = status,
                leaveTypeId = leaveTypeId,
                checkInTime = checkInTime,
                checkOutTime = checkOutTime,
                overtimeMinutes = overtimeMinutes,
                note = note
            )
            onSaved(undo)
        }
    }

    fun undoAttendanceMutation(snapshot: AttendanceMutationUndoSnapshot) {
        viewModelScope.launch {
            repository.undoAttendanceMutation(snapshot)
        }
    }

    fun markAllPresent(dateKey: Int, overwriteExisting: Boolean = false, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val count = repository.markAllPresent(dateKey, overwriteExisting)
            onDone(count)
        }
    }

    fun saveLeaveType(leaveType: LeaveTypeEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLeaveType(leaveType)
            onDone()
        }
    }

    fun saveLeaveRequest(request: LeaveRequestEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLeaveRequest(request)
            onDone()
        }
    }

    fun saveHoliday(holiday: HolidayEntity, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveHoliday(holiday)
            onDone()
        }
    }

    fun deleteHoliday(holidayId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteHoliday(holidayId)
            onDone()
        }
    }

    fun importIndianHolidays(year: Int, onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val added = repository.importIndianHolidays(year)
            onDone(added)
        }
    }

    // ========================================================================
    // STEP 6B ACTIONS: PAYROLL, SALARY PAYMENTS, ADVANCES & PAYSLIPS
    // ========================================================================

    fun savePayrollSetting(setting: PayrollSettingEntity, onSaved: (PayrollSettingEntity) -> Unit = {}) {
        viewModelScope.launch {
            val saved = repository.savePayrollSetting(setting)
            onSaved(saved)
        }
    }

    fun runDraftPayroll(year: Int, month1Based: Int, onDone: (PayrollRunEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val run = repository.createOrRefreshDraftPayrollRun(year, month1Based)
            onDone(run)
        }
    }

    fun updatePayrollLine(updatedLine: PayrollLineEntity, onDone: (PayrollRunEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val run = repository.updatePayrollLine(updatedLine)
            onDone(run)
        }
    }

    fun approvePayrollRun(runId: String, onDone: (PayrollRunEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val run = repository.approvePayrollRun(runId)
            onDone(run)
        }
    }

    fun unlockPayrollRun(runId: String, reason: String, onDone: (PayrollRunEntity?) -> Unit = {}) {
        viewModelScope.launch {
            val run = repository.unlockPayrollRun(runId, reason)
            onDone(run)
        }
    }

    fun recordSalaryPayment(
        lineId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (PayrollPaymentEntity?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val payment = repository.recordSalaryPayment(
                lineId = lineId,
                amountPaise = amountPaise,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                paymentDateMs = paymentDateMs,
                referenceNo = referenceNo,
                note = note
            )
            onDone(payment)
        }
    }

    fun payWholePayrollRun(
        runId: String,
        paymentMode: String,
        bankAccountId: String,
        paymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (Int) -> Unit = {}
    ) {
        viewModelScope.launch {
            val count = repository.payWholePayrollRun(
                runId = runId,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                paymentDateMs = paymentDateMs,
                referenceNo = referenceNo,
                note = note
            )
            onDone(count)
        }
    }

    fun reverseSalaryPayment(paymentId: String, reason: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = repository.reverseSalaryPayment(paymentId, reason)
            onDone(ok)
        }
    }

    fun saveAdvanceLoan(advance: AdvanceLoanEntity, onSaved: (AdvanceLoanEntity) -> Unit = {}) {
        viewModelScope.launch {
            val saved = repository.saveAdvanceLoan(advance)
            onSaved(saved)
        }
    }

    fun recordManualAdvanceRepayment(
        advanceLoanId: String,
        amountPaise: Long,
        paymentMode: String,
        bankAccountId: String,
        repaymentDateMs: Long,
        referenceNo: String,
        note: String,
        onDone: (AdvanceRecoveryEntity?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val rec = repository.recordManualAdvanceRepayment(
                advanceLoanId = advanceLoanId,
                amountPaise = amountPaise,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                repaymentDateMs = repaymentDateMs,
                referenceNo = referenceNo,
                note = note
            )
            onDone(rec)
        }
    }

    fun updatePayslipPdfPath(payslipId: String, pdfPath: String) {
        viewModelScope.launch {
            repository.updatePayslipPdfPath(payslipId, pdfPath)
        }
    }

    // ========================================================================
    // STEP 7A-1 ACTIONS: GST SETTINGS, RETURN SNAPSHOTS & EXPORT HISTORY
    // ========================================================================

    fun saveGstSetting(
        setting: GstSettingEntity,
        onSaved: (GstSettingEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveGstSetting(setting)
            onSaved(saved)
        }
    }

    fun saveGstReturnSnapshot(
        snapshot: GstReturnSnapshotEntity,
        onSaved: (GstReturnSnapshotEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveGstReturnSnapshot(snapshot)
            onSaved(saved)
        }
    }

    fun recordGstExportLog(
        log: GstExportLogEntity,
        onSaved: (GstExportLogEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.recordGstExportLog(log)
            onSaved(saved)
        }
    }

    // ========================================================================
    // STEP 7A-2 ACTIONS: DUE DATES, E-INVOICE, E-WAY BILL & GSTR-2B
    // ========================================================================

    fun saveGstDueDate(
        rule: GstDueDateEntity,
        onSaved: (GstDueDateEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveGstDueDate(rule)
            onSaved(saved)
        }
    }

    fun saveEinvoiceInfo(
        info: EinvoiceInfoEntity,
        onSaved: (EinvoiceInfoEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveEinvoiceInfo(info)
            onSaved(saved)
        }
    }

    fun saveEwayInfo(
        info: EwayInfoEntity,
        onSaved: (EwayInfoEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveEwayInfo(info)
            onSaved(saved)
        }
    }

    fun saveGstr2bReconciliation(
        importEntity: Gstr2bImportEntity,
        rows: List<Gstr2bRowEntity>,
        replaceExistingForPeriod: Boolean = true,
        onSaved: (Gstr2bImportEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveGstr2bReconciliation(importEntity, rows, replaceExistingForPeriod)
            onSaved(saved)
        }
    }

    fun updateGstr2bRowAction(
        row: Gstr2bRowEntity,
        updateTxnItc: Boolean = false,
        acceptPortalAmountsOnTxn: Boolean = false,
        onSaved: (Gstr2bRowEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.updateGstr2bRowAction(row, updateTxnItc, acceptPortalAmountsOnTxn)
            onSaved(saved)
        }
    }

    // ========================================================================
    // STEP 7B-1 ACTIONS: OPENING BALANCES, CAPITAL/DRAWINGS, ACCOUNT HEADS,
    //                    FINANCIAL YEAR CLOSING & REPORT FAVOURITES
    // ========================================================================

    fun saveOpeningBalancesForFy(
        fyCode: String,
        entries: List<OpeningBalanceEntity>,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.saveOpeningBalancesForFy(fyCode, entries)
            onSaved()
        }
    }

    fun recordCapitalEntry(
        entryType: String,
        amountPaise: Long,
        entryDateMs: Long,
        paymentMode: String,
        bankAccountId: String = "",
        bankAccountName: String = "",
        category: String = "",
        note: String = "",
        onSaved: (CapitalEntryEntity?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.recordCapitalEntry(
                entryType = entryType,
                amountPaise = amountPaise,
                entryDateMs = entryDateMs,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                bankAccountName = bankAccountName,
                category = category,
                note = note
            )
            onSaved(saved)
        }
    }

    fun deleteCapitalEntry(entryId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCapitalEntry(entryId)
            onDeleted()
        }
    }

    fun saveAccountHeadMapping(
        mapping: AccountHeadMappingEntity,
        onSaved: (AccountHeadMappingEntity) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.saveAccountHeadMapping(mapping)
            onSaved(saved)
        }
    }

    fun closeFinancialYear(
        snapshot: FyClosingSnapshotEntity,
        nextFyCode: String,
        nextFyOpeningBalances: List<OpeningBalanceEntity>,
        nextFinancialYear: FinancialYearEntity?,
        lockClosedYear: Boolean,
        onClosed: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.closeFinancialYear(
                snapshot = snapshot,
                nextFyCode = nextFyCode,
                nextFyOpeningBalances = nextFyOpeningBalances,
                nextFinancialYear = nextFinancialYear,
                lockClosedYear = lockClosedYear
            )
            onClosed()
        }
    }

    fun toggleFyLock(fyCode: String, locked: Boolean, reason: String = "", onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.toggleFyLock(fyCode, locked, reason)
            onDone()
        }
    }

    fun toggleReportFavourite(reportId: String) {
        viewModelScope.launch {
            repository.toggleReportFavourite(reportId)
        }
    }

    fun recordReportOpened(reportId: String) {
        viewModelScope.launch {
            repository.recordReportOpened(reportId)
        }
    }

    // ========================================================================
    // STEP 7B-2 ACTIONS: INCOME-TAX SUPPORT DATA
    // ========================================================================

    fun saveTaxSetting(setting: TaxSettingEntity, syncPanToCompany: Boolean = true, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTaxSetting(setting, syncPanToCompany)
            onSaved()
        }
    }

    fun saveLawSectionMap(map: LawSectionMapEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveLawSectionMap(map)
            onSaved()
        }
    }

    fun saveAssetBlock(block: AssetBlockEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveAssetBlock(block)
            onSaved()
        }
    }

    fun saveFixedAsset(asset: FixedAssetEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveFixedAsset(asset)
            onSaved()
        }
    }

    fun deleteFixedAsset(assetId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteFixedAsset(assetId)
            onDeleted()
        }
    }

    fun saveTdsSection(section: TdsSectionEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTdsSection(section)
            onSaved()
        }
    }

    fun saveTdsEntry(entry: TdsEntryEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTdsEntry(entry)
            onSaved()
        }
    }

    fun deleteTdsEntry(entryId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTdsEntry(entryId)
            onDeleted()
        }
    }

    fun updateTdsForm26AsAmount(entryId: String, amountPaise: Long, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateTdsForm26AsAmount(entryId, amountPaise)
            onSaved()
        }
    }

    fun saveTcsEntry(entry: TcsEntryEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTcsEntry(entry)
            onSaved()
        }
    }

    fun deleteTcsEntry(entryId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteTcsEntry(entryId)
            onDeleted()
        }
    }

    fun updateTcsForm26AsAmount(entryId: String, amountPaise: Long, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.updateTcsForm26AsAmount(entryId, amountPaise)
            onSaved()
        }
    }

    fun recordAdvanceTaxChallan(
        fyCode: String,
        instalmentLabel: String,
        paymentDateMs: Long,
        amountPaise: Long,
        bsrCode: String,
        challanSerialNo: String,
        paymentMode: String,
        bankAccountId: String = "",
        bankAccountName: String = "",
        postAsTaxExpense: Boolean = false,
        note: String = "",
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordAdvanceTaxChallan(
                fyCode = fyCode,
                instalmentLabel = instalmentLabel,
                paymentDateMs = paymentDateMs,
                amountPaise = amountPaise,
                bsrCode = bsrCode,
                challanSerialNo = challanSerialNo,
                paymentMode = paymentMode,
                bankAccountId = bankAccountId,
                bankAccountName = bankAccountName,
                postAsTaxExpense = postAsTaxExpense,
                note = note
            )
            onSaved()
        }
    }

    fun deleteAdvanceTaxChallan(paymentId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAdvanceTaxChallan(paymentId)
            onDeleted()
        }
    }

    fun saveTaxSlab(slab: TaxSlabEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTaxSlab(slab)
            onSaved()
        }
    }

    fun saveTaxInstalmentDate(instalment: TaxInstalmentDateEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveTaxInstalmentDate(instalment)
            onSaved()
        }
    }

    // ========================================================================
    // STEP 7B-3 ACTIONS: ITR DATA SHEET NOTES & CA PACK WORKER
    // ========================================================================

    fun saveItrDatasheetNote(note: ItrDatasheetNoteEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repository.saveItrDatasheetNote(note)
            onSaved()
        }
    }

    fun deleteItrDatasheetNote(noteId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteItrDatasheetNote(noteId)
            onDeleted()
        }
    }

    fun startCaPackBuild(
        context: android.content.Context,
        options: com.example.core.model.CaPackBuildOptions
    ) {
        val companyId = appPrefs.value.activeCompanyId
        if (companyId.isBlank()) return
        com.example.core.model.CaPackWorkScheduler.enqueueBuild(
            context = context,
            options = options.copy(companyId = companyId)
        )
    }

    fun cancelCaPackBuild(context: android.content.Context) {
        com.example.core.model.CaPackWorkScheduler.cancelActiveBuild(context)
    }

    fun resetCaPackProgress() {
        com.example.core.model.CaPackProgressBus.reset()
    }

    fun deleteCaPackLog(logId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteCaPackLog(logId)
            onDeleted()
        }
    }

    // ========================================================================
    // STEP 8A ACTIONS: ENCRYPTED .vbk BACKUP & RESTORE ENGINE
    // ========================================================================

    fun refreshBackupRestoreSecurityMeta() {
        viewModelScope.launch {
            _hasAppLockConfigured.value = repository.hasAppLockConfigured()
            _pendingSafetySnapshotPath.value = repository.getPendingSafetySnapshotPath()
        }
    }

    fun startVbkBackup(
        context: android.content.Context,
        options: com.example.core.backup.VbkBackupOptions,
        password: CharArray?
    ) {
        val companyId = appPrefs.value.activeCompanyId
        com.example.core.backup.VbkBackupWorkScheduler.enqueueBackup(
            context = context,
            options = options.copy(companyId = companyId),
            password = password
        )
    }

    fun cancelVbkBackup(context: android.content.Context) {
        com.example.core.backup.VbkBackupWorkScheduler.cancelActiveBackup(context)
    }

    fun resetVbkBackupProgress() {
        com.example.core.backup.VbkBackupProgressBus.reset()
    }

    fun pickRestoreUri(
        context: android.content.Context,
        uri: android.net.Uri,
        displayName: String,
        sizeBytes: Long,
        lockedMode: com.example.core.backup.VbkRestoreMode? = null
    ) {
        // Cleanup any previous staged session
        _vbkRestoreUiState.value.preparedSession?.cleanup()
        _vbkRestoreUiState.value = com.example.feature.settings.VbkRestoreUiState(
            stage = com.example.feature.settings.VbkRestoreUiStage.INSPECTING,
            selectedUriString = uri.toString(),
            selectedFileName = displayName,
            selectedFileSizeBytes = sizeBytes,
            progressPercent = 15,
            progressMessage = "Inspecting backup header…",
            lockedMode = lockedMode
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val appContext = context.applicationContext
                _hasAppLockConfigured.value = repository.hasAppLockConfigured()
                val header = com.example.core.backup.VbkRestoreEngine.inspectPublicHeader(appContext, uri)
                if (header.encrypted) {
                    _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                        stage = com.example.feature.settings.VbkRestoreUiStage.PASSWORD_REQUIRED,
                        isEncrypted = true,
                        iterations = header.iterations,
                        passwordError = null
                    )
                } else {
                    prepareRestoreInternal(appContext, uri, displayName, sizeBytes, null)
                }
            } catch (e: com.example.core.backup.VbkException) {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                    errorMessage = e.message ?: e.code.defaultUserMessage
                )
            } catch (_: Throwable) {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                    errorMessage = com.example.core.backup.VbkErrorCode.CORRUPTED_OR_TRUNCATED.defaultUserMessage
                )
            }
        }
    }

    fun submitRestorePassword(context: android.content.Context, password: CharArray) {
        val current = _vbkRestoreUiState.value
        val uri = android.net.Uri.parse(current.selectedUriString)
        _vbkRestoreUiState.value = current.copy(
            stage = com.example.feature.settings.VbkRestoreUiStage.INSPECTING,
            passwordError = null,
            progressPercent = 20,
            progressMessage = "Decrypting backup & verifying checksums…"
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                prepareRestoreInternal(
                    context = context.applicationContext,
                    uri = uri,
                    displayName = current.selectedFileName,
                    sizeBytes = current.selectedFileSizeBytes,
                    password = password
                )
            } finally {
                password.fill('\u0000')
            }
        }
    }

    private fun prepareRestoreInternal(
        context: android.content.Context,
        uri: android.net.Uri,
        displayName: String,
        sizeBytes: Long,
        password: CharArray?
    ) {
        try {
            val prepared = com.example.core.backup.VbkRestoreEngine.prepareRestoreSession(
                context = context,
                sourceFileName = displayName,
                sourceSizeBytes = sizeBytes,
                inputProvider = {
                    context.contentResolver.openInputStream(uri)
                        ?: throw com.example.core.backup.VbkException(
                            com.example.core.backup.VbkErrorCode.DESTINATION_UNAVAILABLE
                        )
                },
                password = password,
                currentDatabase = repository.getLiveDatabase(),
                onProgress = { pct, msg ->
                    _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                        progressPercent = pct,
                        progressMessage = msg
                    )
                }
            )
            _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                stage = com.example.feature.settings.VbkRestoreUiStage.SUMMARY_READY,
                preparedSession = prepared,
                passwordError = null,
                progressPercent = 100,
                progressMessage = "Verified"
            )
        } catch (e: com.example.core.backup.VbkException) {
            if (e.code == com.example.core.backup.VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED && password != null) {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.PASSWORD_REQUIRED,
                    passwordError = e.message ?: com.example.core.backup.VbkErrorCode.WRONG_PASSWORD_OR_DAMAGED.defaultUserMessage
                )
            } else {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                    errorMessage = e.message ?: e.code.defaultUserMessage
                )
            }
        } catch (_: Throwable) {
            _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                errorMessage = com.example.core.backup.VbkErrorCode.CORRUPTED_OR_TRUNCATED.defaultUserMessage
            )
        }
    }

    fun executePreparedRestore(
        context: android.content.Context,
        mode: com.example.core.backup.VbkRestoreMode
    ) {
        val prepared = _vbkRestoreUiState.value.preparedSession ?: return
        val liveDb = repository.getLiveDatabase() ?: return
        _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
            stage = com.example.feature.settings.VbkRestoreUiStage.RESTORING,
            progressPercent = 5,
            progressMessage = "Preparing restore…"
        )
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val result = com.example.core.backup.VbkRestoreEngine.executeRestore(
                    context = context.applicationContext,
                    liveDatabase = liveDb,
                    currentPrefs = repository.appPrefs.value,
                    session = prepared,
                    mode = mode,
                    createSafetySnapshot = true,
                    strictReconciliation = true,
                    onProgress = { pct, msg, steps ->
                        _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                            progressPercent = pct,
                            progressMessage = msg,
                            steps = steps
                        )
                    }
                )
                val wasAlreadyOnboarded = repository.appPrefs.value.onboardingCompleted
                if (mode == com.example.core.backup.VbkRestoreMode.REPLACE_ALL) {
                    repository.applyRestoredSettingsAndCompany(
                        restoredSettings = result.restoredSettings,
                        restoredCompanyId = result.restoredCompanyId,
                        safetySnapshotPath = result.safetySnapshotPath,
                        markOnboardingComplete = wasAlreadyOnboarded
                    )
                    applyLanguage(result.restoredSettings.languageCode)
                } else {
                    if (result.safetySnapshotPath.isNotBlank()) {
                        repository.setPendingSafetySnapshotPath(result.safetySnapshotPath)
                    }
                    repository.updatePreferences {
                        it.copy(
                            activeCompanyId = result.restoredCompanyId,
                            onboardingCompleted = true
                        )
                    }
                }
                _pendingSafetySnapshotPath.value = repository.getPendingSafetySnapshotPath()
                _hasAppLockConfigured.value = repository.hasAppLockConfigured()
                _isVaultLocked.value = false
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.COMPLETED_PIN_SETUP,
                    result = result,
                    preparedSession = null,
                    progressPercent = 100,
                    progressMessage = "Restore complete"
                )
            } catch (e: com.example.core.backup.VbkException) {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                    errorMessage = e.message ?: e.code.defaultUserMessage
                )
            } catch (_: Throwable) {
                _vbkRestoreUiState.value = _vbkRestoreUiState.value.copy(
                    stage = com.example.feature.settings.VbkRestoreUiStage.ERROR,
                    errorMessage = "Restore could not be completed. Your existing data remains intact."
                )
            }
        }
    }

    fun completePostRestorePinSetup(
        newPin: String?,
        enableBiometric: Boolean,
        deleteSafetySnapshot: Boolean
    ) {
        val result = _vbkRestoreUiState.value.result
        viewModelScope.launch {
            repository.configurePostRestorePinAndBiometric(newPin, enableBiometric)
            if (deleteSafetySnapshot && result != null && result.safetySnapshotPath.isNotBlank()) {
                repository.deleteSafetySnapshot(result.restoreId, result.safetySnapshotPath)
                _pendingSafetySnapshotPath.value = ""
            }
            _hasAppLockConfigured.value = repository.hasAppLockConfigured()
            _isVaultLocked.value = false
            _vbkRestoreUiState.value = com.example.feature.settings.VbkRestoreUiState()
        }
    }

    fun dismissRestoreFlow() {
        _vbkRestoreUiState.value.preparedSession?.cleanup()
        _vbkRestoreUiState.value = com.example.feature.settings.VbkRestoreUiState()
    }

    fun deleteSafetySnapshot(logId: String, path: String) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            repository.deleteSafetySnapshot(logId, path)
            _pendingSafetySnapshotPath.value = repository.getPendingSafetySnapshotPath()
        }
    }

    // =========================================================================
    // STEP 8B: AUTO-BACKUP, VERIFY BACKUP, EXCEL/CSV IMPORT/EXPORT, VYAPAR
    // =========================================================================

    fun updateAutoBackupSettings(
        transform: (com.example.core.backup.AutoBackupSettings) -> com.example.core.backup.AutoBackupSettings
    ) {
        repository.updateAutoBackupSettings(transform)
    }

    fun dismissFirstInvoiceBackupTip() {
        repository.dismissFirstInvoiceBackupTip()
    }

    fun saveAutoBackupPassword(context: android.content.Context, password: CharArray) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                com.example.core.backup.AutoBackupPasswordVault.savePassword(context.applicationContext, password)
                repository.updateAutoBackupSettings {
                    it.copy(useSavedPassword = true, hasSavedPassword = true)
                }
            } finally {
                password.fill('\u0000')
            }
        }
    }

    fun clearAutoBackupPassword(context: android.content.Context) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            com.example.core.backup.AutoBackupPasswordVault.clearPassword(context.applicationContext)
            repository.updateAutoBackupSettings {
                it.copy(useSavedPassword = false, hasSavedPassword = false)
            }
        }
    }

    fun runAutoBackupNow(
        context: android.content.Context,
        onResult: (com.example.core.backup.AutoBackupRunOutcome) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val db = repository.getLiveDatabase()
            if (db == null) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult(com.example.core.backup.AutoBackupRunOutcome.Failed("Database unavailable", retryable = false))
                }
                return@launch
            }
            val prefs = repository.appPrefs.value
            val activeBiz = companies.value.firstOrNull { it.id == prefs.activeCompanyId }?.businessName
                ?: companies.value.firstOrNull()?.businessName
                ?: "Business"
            val nowMs = System.currentTimeMillis()
            val outcome = com.example.core.backup.AutoBackupEngine.runAutoBackup(
                context = context.applicationContext,
                database = db,
                prefs = prefs,
                settings = prefs.autoBackupSettings,
                businessName = activeBiz,
                nowMs = nowMs
            )
            when (outcome) {
                is com.example.core.backup.AutoBackupRunOutcome.Success -> {
                    repository.recordBackupTimestamp(nowMs)
                    repository.updateAutoBackupSettings {
                        it.copy(
                            transactionsSinceLastBackup = 0,
                            lastAutoBackupAtMs = nowMs,
                            lastAutoBackupStatus = "SUCCESS",
                            lastAutoBackupMessage = "Saved ${outcome.fileName}"
                        )
                    }
                }
                is com.example.core.backup.AutoBackupRunOutcome.PermissionLost -> {
                    repository.updateAutoBackupSettings {
                        it.copy(
                            lastAutoBackupAtMs = nowMs,
                            lastAutoBackupStatus = "PERMISSION_LOST",
                            lastAutoBackupMessage = outcome.message
                        )
                    }
                }
                is com.example.core.backup.AutoBackupRunOutcome.Failed -> {
                    repository.updateAutoBackupSettings {
                        it.copy(
                            lastAutoBackupAtMs = nowMs,
                            lastAutoBackupStatus = "FAILED",
                            lastAutoBackupMessage = outcome.message
                        )
                    }
                }
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(outcome)
            }
        }
    }

    fun inspectVbkHeaderForVerify(
        context: android.content.Context,
        uri: android.net.Uri,
        onResult: (encrypted: Boolean, iterations: Int, error: String?) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val outcome = runCatching {
                com.example.core.backup.VbkRestoreEngine.inspectPublicHeader(context.applicationContext, uri)
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                outcome.fold(
                    onSuccess = { onResult(it.encrypted, it.iterations, null) },
                    onFailure = { onResult(false, com.example.core.backup.VbkConstants.PBKDF2_ITERATIONS, it.message ?: "Not a valid .vbk file") }
                )
            }
        }
    }

    fun verifyBackupFileOnly(
        context: android.content.Context,
        uri: android.net.Uri,
        displayName: String,
        sizeBytes: Long,
        password: CharArray?,
        onResult: (Result<com.example.core.backup.VbkVerificationReport>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = try {
                val appCtx = context.applicationContext
                Result.success(
                    com.example.core.backup.VbkRestoreEngine.verifyBackupFileOnly(
                        context = appCtx,
                        sourceFileName = displayName,
                        sourceSizeBytes = sizeBytes,
                        inputProvider = {
                            appCtx.contentResolver.openInputStream(uri)
                                ?: throw com.example.core.backup.VbkException(com.example.core.backup.VbkErrorCode.DESTINATION_UNAVAILABLE)
                        },
                        password = password
                    )
                )
            } catch (t: Throwable) {
                Result.failure(t)
            } finally {
                password?.fill('\u0000')
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun exportTabularData(
        context: android.content.Context,
        domain: com.example.core.backup.ExportDataDomain,
        format: com.example.core.backup.TabularFileFormat,
        onResult: (Result<com.example.core.backup.ExportFileResult>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                val db = repository.getLiveDatabase() ?: error("Database unavailable")
                val companyId = repository.appPrefs.value.activeCompanyId.ifBlank {
                    companies.value.firstOrNull()?.id.orEmpty()
                }
                val businessName = companies.value.firstOrNull { it.id == companyId }?.businessName
                    ?: companies.value.firstOrNull()?.businessName
                    ?: "Business"
                com.example.core.backup.TabularImportExportEngine.exportDomain(
                    context = context.applicationContext,
                    database = db,
                    companyId = companyId,
                    businessName = businessName,
                    domain = domain,
                    format = format
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun generateImportTemplate(
        context: android.content.Context,
        domain: com.example.core.backup.ImportDataDomain,
        format: com.example.core.backup.TabularFileFormat,
        onResult: (Result<com.example.core.backup.ExportFileResult>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                com.example.core.backup.TabularImportExportEngine.generateImportTemplate(
                    context = context.applicationContext,
                    domain = domain,
                    format = format
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun previewTabularImport(
        domain: com.example.core.backup.ImportDataDomain,
        sheet: com.example.core.backup.ParsedTabularSheet,
        mapping: Map<String, Int>,
        onResult: (Result<com.example.core.backup.ImportPreviewResult>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                val db = repository.getLiveDatabase() ?: error("Database unavailable")
                val companyId = repository.appPrefs.value.activeCompanyId.ifBlank {
                    companies.value.firstOrNull()?.id.orEmpty()
                }
                com.example.core.backup.TabularImportExportEngine.previewImport(
                    database = db,
                    companyId = companyId,
                    domain = domain,
                    sheet = sheet,
                    mapping = mapping
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun commitTabularImport(
        context: android.content.Context,
        preview: com.example.core.backup.ImportPreviewResult,
        skipInvalidRows: Boolean,
        duplicatePolicy: com.example.core.backup.DuplicateHandlingPolicy,
        onResult: (Result<com.example.core.backup.ImportCommitResult>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                val db = repository.getLiveDatabase() ?: error("Database unavailable")
                val companyId = repository.appPrefs.value.activeCompanyId.ifBlank {
                    companies.value.firstOrNull()?.id.orEmpty()
                }
                val fyStart = companies.value.firstOrNull { it.id == companyId }?.fyStartMonth
                    ?: repository.appPrefs.value.fyStartMonth
                com.example.core.backup.TabularImportExportEngine.commitImport(
                    context = context.applicationContext,
                    database = db,
                    companyId = companyId,
                    fyStartMonth = fyStart,
                    preview = preview,
                    skipInvalidRows = skipInvalidRows,
                    duplicatePolicy = duplicatePolicy
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun previewVyaparImport(
        partiesSheet: com.example.core.backup.ParsedTabularSheet?,
        itemsSheet: com.example.core.backup.ParsedTabularSheet?,
        balancesSheet: com.example.core.backup.ParsedTabularSheet?,
        onResult: (Result<com.example.core.backup.VyaparImportPreview>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                val db = repository.getLiveDatabase() ?: error("Database unavailable")
                val companyId = repository.appPrefs.value.activeCompanyId.ifBlank {
                    companies.value.firstOrNull()?.id.orEmpty()
                }
                com.example.core.backup.VyaparImportEngine.buildPreview(
                    database = db,
                    companyId = companyId,
                    partiesSheet = partiesSheet,
                    itemsSheet = itemsSheet,
                    balancesSheet = balancesSheet
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    fun commitVyaparImport(
        context: android.content.Context,
        preview: com.example.core.backup.VyaparImportPreview,
        duplicatePolicy: com.example.core.backup.DuplicateHandlingPolicy,
        onResult: (Result<com.example.core.backup.VyaparImportResult>) -> Unit
    ) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val res = runCatching {
                val db = repository.getLiveDatabase() ?: error("Database unavailable")
                val companyId = repository.appPrefs.value.activeCompanyId.ifBlank {
                    companies.value.firstOrNull()?.id.orEmpty()
                }
                com.example.core.backup.VyaparImportEngine.commitVyaparImport(
                    context = context.applicationContext,
                    database = db,
                    companyId = companyId,
                    preview = preview,
                    duplicatePolicy = duplicatePolicy
                )
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(res)
            }
        }
    }

    companion object {
        fun provideFactory(repository: CoreRepository): androidx.lifecycle.ViewModelProvider.Factory =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return VanijyaViewModel(repository) as T
                }
            }
    }
}

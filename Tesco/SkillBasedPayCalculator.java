// Tesco — Skill-Based Pay Calculator (WIP). Task: see README.md
import java.util.List;

class SkillBasedPayCalculator {
    public static void main(String[] args) {

        List<Shifts> shifts = List.of(new Shifts(1001, Skill.Bakery, 8), new Shifts(1003, Skill.Security, 4));
        Employee e1 = new Employee(1001, shifts, ContractType.PERMANENT);
        Employee e2 = new Employee(007, shifts, ContractType.PERMANENT);

        System.out.println(skillBasedPaymentCalculator(List.of(e1, e2)));
    }


    static List<String> skillBasedPaymentCalculator(List<Employee> employees) {
        for (Employee employee : employees) {
            long extraRewards = 0;  //store reward for every skill.
            List<Shifts> shifts = employee.getShifts();
            for (Shifts shift : shifts) {
                Skill skill = shift.getSkill();
                switch (skill) {
                    case Skill.Bakery:
                        extraRewards = (long) 2 * shift.getDuration();
                        break;
                    case Skill.Cleaning:
                        extraRewards = (long) 1 * shift.getDuration();
                        break;
                }
            }
            double totalReward = extraRewards + employee.getBaseSalary();
        }
        return null;
    }

    public static class Employee {
        int id;
        List<Shifts> shifts;
        ContractType contractType;
        double baseSalary;

        public Employee(int id, List<Shifts> shifts, ContractType contractType) {
            this.id = id;
            this.shifts = shifts;
            this.contractType = contractType;
            this.baseSalary = setBaseSalary(contractType, shifts);
        }

        public int getId() {
            return id;
        }

        public List<Shifts> getShifts() {
            return shifts;
        }

        public ContractType getContractType() {
            return contractType;
        }

        public double getBaseSalary() {
            return baseSalary;
        }

        private double setBaseSalary(ContractType contractType, List<Shifts> shifts) {
            int totalHours = 0;
            double multiplicator = 0;
            for (Shifts shift : shifts) {
                totalHours = +shift.getDuration();
                switch (contractType) {
                    case ContractType.PERMANENT:
                        multiplicator = 12.5;
                        break;
                    case ContractType.AGENCY, ContractType.ZERO_HOURS:
                        multiplicator = 13;
                        break;
                }

            }
            return totalHours * multiplicator;
        }

    }

    public static class Shifts {
        int id;
        Skill skill;
        int duration;

        public Shifts(int id, Skill skill, int duration) {
            this.id = id;
            this.skill = skill;
            this.duration = duration;
        }

        public int getId() {
            return id;
        }

        public Skill getSkill() {
            return skill;
        }

        public int getDuration() {
            return duration;
        }
    }
    enum ContractType {
        PERMANENT,
        AGENCY,
        ZERO_HOURS
    }
    enum Skill {
        Bakery,
        Checkout,
        Cashier,
        Security,
        Cleaning
    }
}

//class TestScratch {
//
//    public void skillBasedPaymentCalculatorTest (){
//        List<SkillBasedPayCalculator.Shifts> shifts = List.of(new SkillBasedPayCalculator.Shifts(1001, "Bakery", 8), new SkillBasedPayCalculator.Shifts(1003, "Security", 4));
//        SkillBasedPayCalculator.Employee e1 = new SkillBasedPayCalculator.Employee(1001, shifts, "permanent");
//        SkillBasedPayCalculator.Employee e2 = new SkillBasedPayCalculator.Employee(007, shifts, "Permanent");
//        List<String> list = SkillBasedPayCalculator.skillBasedPaymentCalculator(List.of(e1));
//
//        Assertions.assertEquals(8*2+4, Integer.valueOf(list.get(0)));
//
//    }
//}